package vn.io.vohuydang.noi_tu_backend.game;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;

import vn.io.vohuydang.noi_tu_backend.dictionary.Dictionary;
import vn.io.vohuydang.noi_tu_backend.dictionary.Word;
import vn.io.vohuydang.noi_tu_backend.game.SoloView.Reason;
import vn.io.vohuydang.noi_tu_backend.game.SoloView.Rejection;
import vn.io.vohuydang.noi_tu_backend.history.GameMode;
import vn.io.vohuydang.noi_tu_backend.history.GameRecorder;
import vn.io.vohuydang.noi_tu_backend.history.GameResult;

/**
 * Solo games against the bot, one per player, held in memory.
 *
 * <p>Three things act on a game: the player's words (STOMP threads), the bot's move and the turn timer (scheduler
 * threads). {@link Game} isn't thread-safe, so every action runs inside {@code synchronized (game)}: one at a time per
 * game, while different games never wait for each other. After every change the player is sent the whole
 * {@link SoloView} on {@code /user/queue/solo}.
 *
 * <p>When a game ends it is handed to the {@link GameRecorder} once (the {@code recorded} flag), which only queues the
 * database write, so the game lock is never held during it. A daily challenge is the same game with a fixed opening word.
 */
@Service
public class SoloGames {

    static final String BOT = "bot";
    static final String DESTINATION = "/queue/solo";
    /** A short pause before the bot answers, so its move doesn't appear in the same instant as yours. */
    static final Duration BOT_THINKING = Duration.ofMillis(900);
    /** How long a finished game stays readable (a page reconnecting shows the result) before it is forgotten. */
    static final Duration FINISHED_GAME_KEPT = Duration.ofMinutes(10);
    /** How long a player may be disconnected before their game is dropped; same as a room's reconnect grace. */
    static final Duration AWAY_GRACE = Duration.ofSeconds(20);

    private final Dictionary dictionary;
    private final EasyBot easyBot;
    private final HardBot hardBot;
    private final SimpMessageSendingOperations messages;
    private final TaskScheduler scheduler;
    private final Clock clock;
    private final GameRecorder recorder;
    /** Each player's current game. */
    private final Map<String, Run> runs = new ConcurrentHashMap<>();

    /** A game plus what the recorder needs to know about it. Fields other than {@code game} are guarded by {@code synchronized (game)}. */
    private static final class Run {
        final Game game;
        final Bot bot;
        final GameMode mode;
        /** The Vietnam date of a daily challenge; null otherwise. */
        final LocalDate daily;
        final String id = UUID.randomUUID().toString();
        final Instant startedAt;
        boolean recorded;
        /** Ticket of the current "player is away" timer; 0 when the player is connected. */
        long awayTicket;
        long awayTickets;

        Run(Game game, Bot bot, GameMode mode, LocalDate daily, Instant startedAt) {
            this.game = game;
            this.bot = bot;
            this.mode = mode;
            this.daily = daily;
            this.startedAt = startedAt;
        }
    }

    SoloGames(Dictionary dictionary, EasyBot easyBot, HardBot hardBot, SimpMessageSendingOperations messages,
            @Qualifier("gameScheduler") TaskScheduler scheduler, Clock clock, GameRecorder recorder) {
        this.dictionary = dictionary;
        this.easyBot = easyBot;
        this.hardBot = hardBot;
        this.messages = messages;
        this.scheduler = scheduler;
        this.clock = clock;
        this.recorder = recorder;
    }

    /** Starts a new game for this player (replacing any old one). The bot opens. */
    public void start(String player, Difficulty difficulty) {
        begin(player, difficulty == Difficulty.HARD ? hardBot : easyBot, GameMode.SOLO, null, null);
    }

    /**
     * Starts today's daily challenge: a game against the easy bot whose chain already holds {@code startWord}, played
     * by the "bot", so the player answers it first.
     */
    public void startDaily(String player, Word startWord, LocalDate date) {
        begin(player, easyBot, GameMode.DAILY, startWord, date);
    }

    private void begin(String player, Bot bot, GameMode mode, Word seed, LocalDate daily) {
        Instant now = clock.instant();
        Game game = new Game(dictionary, GameRules.STANDARD, List.of(BOT, player), now);
        Run run = new Run(game, bot, mode, daily, now);
        runs.put(player, run);
        synchronized (game) {
            if (seed != null) {
                game.seedFirstWord(seed, now);
            }
            recorder.started(mode, List.of(player));
            publish(player, run, null);
            afterTurnChange(player, game);
        }
    }

    /** The player sends a word. Whatever happens, they get the new view, with the reason if it didn't count. */
    public void play(String player, String text) {
        Run run = runs.get(player);
        if (run == null) {
            return;
        }
        Game game = run.game;
        synchronized (game) {
            PlayResult result = game.play(player, text == null ? "" : text, clock.instant());
            Rejection rejection = switch (result) {
                case PlayResult.Accepted _ -> null;
                case PlayResult.Rejected rejected -> new Rejection(text, Reason.valueOf(rejected.reason().name()));
                case PlayResult.NotYourTurn _ -> new Rejection(text, Reason.NOT_YOUR_TURN);
                case PlayResult.TooLate _ -> new Rejection(text, Reason.TOO_LATE);
                case PlayResult.GameOver _ -> new Rejection(text, Reason.GAME_OVER);
            };
            publish(player, run, rejection);
            if (rejection == null) {
                afterTurnChange(player, game);
            }
        }
    }

    /** Sends the current view again, e.g. after the page reconnected. */
    public void resend(String player) {
        Run run = runs.get(player);
        if (run != null) {
            synchronized (run.game) {
                publish(player, run, null);
            }
        }
    }

    /** True if the player has a game that is still being played. */
    public boolean hasActiveGame(String player) {
        Run run = runs.get(player);
        if (run == null) {
            return false;
        }
        synchronized (run.game) {
            return !run.game.isFinished();
        }
    }

    /** The player's last connection dropped: their game is dropped after {@link #AWAY_GRACE} unless they come back. */
    public void markAway(String player) {
        Run run = runs.get(player);
        if (run == null) {
            return;
        }
        synchronized (run.game) {
            if (run.awayTicket != 0) {
                return;
            }
            long ticket = ++run.awayTickets;
            run.awayTicket = ticket;
            scheduler.schedule(() -> awayExpired(player, run, ticket), clock.instant().plus(AWAY_GRACE));
        }
    }

    /** The player connected again: any away timer becomes harmless. */
    public void markPresent(String player) {
        Run run = runs.get(player);
        if (run != null) {
            synchronized (run.game) {
                run.awayTicket = 0;
            }
        }
    }

    private void awayExpired(String player, Run run, long ticket) {
        synchronized (run.game) {
            if (run.awayTicket == ticket) {
                runs.remove(player, run);
            }
        }
    }

    /** Forgets a finished game later, unless the player has started another one since. */
    private void forgetLater(String player, Run run) {
        scheduler.schedule(() -> runs.remove(player, run), clock.instant().plus(FINISHED_GAME_KEPT));
    }

    /** A new turn began: let the bot think if it's its turn, and set the timer for whoever's turn it is. */
    private void afterTurnChange(String player, Game game) {
        if (game.isFinished()) {
            return;
        }
        if (BOT.equals(game.currentPlayer())) {
            scheduler.schedule(() -> botMove(player, game), clock.instant().plus(BOT_THINKING));
        }
        scheduler.schedule(() -> timeOut(player, game), game.deadline().plus(GameRules.STANDARD.grace()));
    }

    private void botMove(String player, Game game) {
        synchronized (game) {
            Run run = runs.get(player);
            if (run == null || run.game != game || game.isFinished() || !BOT.equals(game.currentPlayer())) {
                return;
            }
            Instant now = clock.instant();
            Optional<Word> word = run.bot.choose(game);
            if (word.isPresent()) {
                game.play(BOT, word.get().toString(), now);
            } else {
                game.resign(BOT, now);
            }
            publish(player, run, null);
            afterTurnChange(player, game);
        }
    }

    /** Runs at deadline + grace. Does nothing if a word arrived in time, because the deadline has moved on. */
    private void timeOut(String player, Game game) {
        synchronized (game) {
            Run run = runs.get(player);
            if (run != null && run.game == game && game.timeOut(clock.instant()).isPresent()) {
                publish(player, run, null);
            }
        }
    }

    /** Records the game if it just ended (once), then sends the player the new view. Caller holds the game's lock. */
    private void publish(String player, Run run, Rejection rejection) {
        recordIfFinished(player, run);
        send(player, run, rejection);
    }

    private void recordIfFinished(String player, Run run) {
        Game game = run.game;
        if (!game.isFinished() || run.recorded) {
            return;
        }
        run.recorded = true;
        forgetLater(player, run);
        String winner = game.winner().filter(player::equals).orElse(null);
        recorder.finished(new GameResult(run.id, run.mode, run.startedAt, clock.instant(), game.chain().size(),
                List.of(player), winner, run.daily));
    }

    private void send(String player, Run run, Rejection rejection) {
        Game game = run.game;
        SoloView.Turn turn = game.isFinished() ? null
                : BOT.equals(game.currentPlayer()) ? SoloView.Turn.BOT : SoloView.Turn.YOU;
        SoloView.Outcome outcome = game.winner()
                .map(winner -> winner.equals(player) ? SoloView.Outcome.WON : SoloView.Outcome.LOST)
                .orElse(null);
        List<String> chain = game.chain().stream().map(Word::toString).toList();
        messages.convertAndSendToUser(player, DESTINATION,
                new SoloView(chain, turn, game.deadline(), clock.instant(), outcome, rejection,
                        run.mode == GameMode.DAILY));
    }
}
