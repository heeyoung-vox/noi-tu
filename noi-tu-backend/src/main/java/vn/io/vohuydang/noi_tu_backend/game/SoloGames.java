package vn.io.vohuydang.noi_tu_backend.game;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;

import vn.io.vohuydang.noi_tu_backend.dictionary.Dictionary;
import vn.io.vohuydang.noi_tu_backend.dictionary.Word;
import vn.io.vohuydang.noi_tu_backend.game.SoloView.Reason;
import vn.io.vohuydang.noi_tu_backend.game.SoloView.Rejection;

/**
 * Solo games against the bot, one per player, held in memory.
 *
 * <p>Three things act on a game: the player's words (STOMP threads), the bot's move and the turn timer (scheduler
 * threads). {@link Game} isn't thread-safe, so every action runs inside {@code synchronized (game)}: one at a time per
 * game, while different games never wait for each other. After every change the player is sent the whole
 * {@link SoloView} on {@code /user/queue/solo}.
 */
@Service
public class SoloGames {

    static final String BOT = "bot";
    static final String DESTINATION = "/queue/solo";
    /** A short pause before the bot answers, so its move doesn't appear in the same instant as yours. */
    static final Duration BOT_THINKING = Duration.ofMillis(900);

    private final Dictionary dictionary;
    private final EasyBot bot;
    private final SimpMessageSendingOperations messages;
    private final TaskScheduler scheduler;
    private final Clock clock;
    private final Map<String, Game> games = new ConcurrentHashMap<>();

    SoloGames(Dictionary dictionary, EasyBot bot, SimpMessageSendingOperations messages,
            @Qualifier("gameScheduler") TaskScheduler scheduler, Clock clock) {
        this.dictionary = dictionary;
        this.bot = bot;
        this.messages = messages;
        this.scheduler = scheduler;
        this.clock = clock;
    }

    /** Starts a new game for this player (replacing any old one). The bot opens. */
    public void start(String player) {
        Game game = new Game(dictionary, GameRules.STANDARD, List.of(BOT, player), clock.instant());
        games.put(player, game);
        synchronized (game) {
            send(player, game, null);
            afterTurnChange(player, game);
        }
    }

    /** The player sends a word. Whatever happens, they get the new view, with the reason if it didn't count. */
    public void play(String player, String text) {
        Game game = games.get(player);
        if (game == null) {
            return;
        }
        synchronized (game) {
            PlayResult result = game.play(player, text == null ? "" : text, clock.instant());
            Rejection rejection = switch (result) {
                case PlayResult.Accepted _ -> null;
                case PlayResult.Rejected rejected -> new Rejection(text, Reason.valueOf(rejected.reason().name()));
                case PlayResult.NotYourTurn _ -> new Rejection(text, Reason.NOT_YOUR_TURN);
                case PlayResult.TooLate _ -> new Rejection(text, Reason.TOO_LATE);
                case PlayResult.GameOver _ -> new Rejection(text, Reason.GAME_OVER);
            };
            send(player, game, rejection);
            if (rejection == null) {
                afterTurnChange(player, game);
            }
        }
    }

    /** Sends the current view again, e.g. after the page reconnected. */
    public void resend(String player) {
        Game game = games.get(player);
        if (game != null) {
            synchronized (game) {
                send(player, game, null);
            }
        }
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
            if (!isCurrent(player, game) || game.isFinished() || !BOT.equals(game.currentPlayer())) {
                return;
            }
            Instant now = clock.instant();
            Optional<Word> word = bot.choose(game);
            if (word.isPresent()) {
                game.play(BOT, word.get().toString(), now);
            } else {
                game.resign(BOT, now);
            }
            send(player, game, null);
            afterTurnChange(player, game);
        }
    }

    /** Runs at deadline + grace. Does nothing if a word arrived in time, because the deadline has moved on. */
    private void timeOut(String player, Game game) {
        synchronized (game) {
            if (isCurrent(player, game) && game.timeOut(clock.instant()).isPresent()) {
                send(player, game, null);
            }
        }
    }

    /** A timer from a game the player has since replaced must not touch the new one. */
    private boolean isCurrent(String player, Game game) {
        return games.get(player) == game;
    }

    private void send(String player, Game game, Rejection rejection) {
        SoloView.Turn turn = game.isFinished() ? null
                : BOT.equals(game.currentPlayer()) ? SoloView.Turn.BOT : SoloView.Turn.YOU;
        SoloView.Outcome outcome = game.winner()
                .map(winner -> winner.equals(player) ? SoloView.Outcome.WON : SoloView.Outcome.LOST)
                .orElse(null);
        List<String> chain = game.chain().stream().map(Word::toString).toList();
        messages.convertAndSendToUser(player, DESTINATION,
                new SoloView(chain, turn, game.deadline(), clock.instant(), outcome, rejection));
    }
}
