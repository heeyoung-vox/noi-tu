package vn.io.vohuydang.noi_tu_backend.room;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.random.RandomGenerator;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;

import vn.io.vohuydang.noi_tu_backend.dictionary.Dictionary;
import vn.io.vohuydang.noi_tu_backend.dictionary.Word;
import vn.io.vohuydang.noi_tu_backend.game.Game;
import vn.io.vohuydang.noi_tu_backend.game.GameRules;
import vn.io.vohuydang.noi_tu_backend.game.PlayResult;
import vn.io.vohuydang.noi_tu_backend.game.SoloView.Reason;
import vn.io.vohuydang.noi_tu_backend.game.SoloView.Rejection;
import vn.io.vohuydang.noi_tu_backend.history.GameMode;
import vn.io.vohuydang.noi_tu_backend.history.GameRecorder;
import vn.io.vohuydang.noi_tu_backend.history.GameResult;
import vn.io.vohuydang.noi_tu_backend.room.RoomView.Member;
import vn.io.vohuydang.noi_tu_backend.room.RoomView.Status;

/**
 * Rooms for playing with friends, held in memory: lobby, then a {@link Game}, then the result, then optionally a rematch.
 *
 * <p>Same threading idea as {@code SoloGames}: {@link Game} isn't thread-safe, and people's words (STOMP threads) and
 * the turn timer (scheduler thread) both act on it, so every action on a room runs inside {@code synchronized (room)}.
 * Different rooms never wait for each other. After every change, every member is sent the whole {@link RoomView} on
 * {@code /user/queue/room}.
 *
 * <p>A dropped connection is not leaving: {@link #markAway} flags the player and starts a {@link #RECONNECT_GRACE}
 * timer; {@link #markPresent} before it fires cancels the effect, and if it fires first the player leaves as if they
 * had asked to. The game never waits for an away player: the normal turn timer runs, so they time out like anyone.
 */
@Service
public class Rooms {

    static final String DESTINATION = "/queue/room";
    /** How long a dropped player keeps their place (a page reload or a flaky phone connection). */
    public static final Duration RECONNECT_GRACE = Duration.ofSeconds(20);
    /** How long a finished room nobody left stays open for a rematch before it is deleted. */
    static final Duration FINISHED_ROOM_KEPT = Duration.ofMinutes(30);
    static final int MAX_PLAYERS = 6;
    static final int MIN_PLAYERS_TO_START = 2;

    private final Dictionary dictionary;
    private final SimpMessageSendingOperations messages;
    private final TaskScheduler scheduler;
    private final Clock clock;
    private final RoomCodes codes;
    private final RandomGenerator random;
    private final GameRecorder recorder;
    private final Map<String, Room> rooms = new ConcurrentHashMap<>();
    /** Player id to the code of the room they are in: a player is in at most one room. */
    private final Map<String, String> roomOf = new ConcurrentHashMap<>();

    @Autowired
    Rooms(Dictionary dictionary, SimpMessageSendingOperations messages,
            @Qualifier("gameScheduler") TaskScheduler scheduler, Clock clock, GameRecorder recorder) {
        this(dictionary, messages, scheduler, clock, new SecureRandom(), recorder);
    }

    /** Public so tests in other packages (quick match) can build real rooms with a fixed random. */
    public Rooms(Dictionary dictionary, SimpMessageSendingOperations messages, TaskScheduler scheduler, Clock clock,
            RandomGenerator random, GameRecorder recorder) {
        this.dictionary = dictionary;
        this.messages = messages;
        this.scheduler = scheduler;
        this.clock = clock;
        this.random = random;
        this.recorder = recorder;
        this.codes = new RoomCodes(random);
    }

    /** Opens a new room with this player as host (leaving their old room, if any). */
    public void create(String player, String nickname) {
        exit(player);
        Room room;
        do {
            room = new Room(codes.generate(rooms::containsKey));
        } while (rooms.putIfAbsent(room.code, room) != null);
        synchronized (room) {
            addMember(room, player, nickname);
            room.hostId = player;
            sendAll(room, null, null);
        }
    }

    /** Joins by code (any case, spaces ignored). Fails, to this player only, if the room doesn't exist, is full or has started. */
    public void join(String player, String nickname, String code) {
        String wanted = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
        Room target = rooms.get(wanted);
        if (target != null && wanted.equals(roomOf.get(player))) {
            resend(player);
            return;
        }
        String problem = target == null ? "ROOM_NOT_FOUND" : joinProblem(target);
        if (problem != null) {
            fail(player, problem);
            return;
        }
        exit(player);
        synchronized (target) {
            // Re-check under the lock: the room may have filled up, started or closed since the first look.
            problem = target.deleted ? "ROOM_NOT_FOUND" : joinProblem(target);
            if (problem != null) {
                fail(player, problem);
                return;
            }
            addMember(target, player, nickname);
            sendAll(target, null, null);
        }
    }

    /** The player leaves their room. They always get the "in no room" view back. */
    public void leave(String player) {
        exit(player);
        send(player, RoomView.none(clock.instant()));
    }

    /**
     * Takes the player out of their room, if any, and tells the others. Sends the player nothing: when they are
     * creating or joining another room, the next view they get is that room's, not "in no room".
     */
    private void exit(String player) {
        Room room = roomOf(player);
        if (room == null) {
            return;
        }
        synchronized (room) {
            if (room.deleted || !room.members.contains(player)) {
                roomOf.remove(player, room.code);
                return;
            }
            room.members.remove(player);
            room.away.remove(player);
            roomOf.remove(player, room.code);
            if (room.status == Status.PLAYING) {
                room.game.resign(player, clock.instant());
                if (room.game.isFinished()) {
                    finish(room);
                }
            }
            if (room.members.isEmpty()) {
                room.deleted = true;
                rooms.remove(room.code, room);
                return;
            }
            if (player.equals(room.hostId)) {
                // Prefer someone who is still connected: an away host could not start a rematch.
                room.hostId = room.members.stream().filter(m -> !room.away.containsKey(m)).findFirst()
                        .orElse(room.members.iterator().next());
            }
            sendAll(room, null, null);
            afterTurnChange(room);
        }
    }

    /** The host starts the game, or a rematch once it is finished. Everyone currently in the room plays, in random order. */
    public void start(String player) {
        Room room = roomOf(player);
        if (room == null) {
            fail(player, "NOT_IN_ROOM");
            return;
        }
        synchronized (room) {
            String problem = room.deleted ? "NOT_IN_ROOM"
                    : !player.equals(room.hostId) ? "NOT_HOST"
                    : room.status == Status.PLAYING ? "ROOM_STARTED"
                    : room.members.size() < MIN_PLAYERS_TO_START ? "NEED_MORE_PLAYERS" : null;
            if (problem != null) {
                fail(player, problem);
                return;
            }
            begin(room);
        }
    }

    /** Caller holds the room's lock. Everyone in the room plays, in random order. */
    private void begin(Room room) {
        List<String> order = new ArrayList<>(room.members);
        Collections.shuffle(order, random);
        room.game = new Game(dictionary, GameRules.STANDARD, order, clock.instant());
        room.status = Status.PLAYING;
        room.gameId = UUID.randomUUID().toString();
        room.gameStartedAt = clock.instant();
        room.recorded = false;
        recorder.started(room.quick ? GameMode.QUICK : GameMode.ROOM, order);
        sendAll(room, null, null);
        afterTurnChange(room);
    }

    /** Caller holds the room's lock. The game just ended: record it and schedule the room's cleanup. */
    private void finish(Room room) {
        room.status = Status.FINISHED;
        recordFinished(room);
        long token = ++room.finishedToken;
        scheduler.schedule(() -> finishedExpired(room, token), clock.instant().plus(FINISHED_ROOM_KEPT));
    }

    /** Runs when a finished room has been idle for {@link #FINISHED_ROOM_KEPT}. Does nothing if a rematch started since. */
    private void finishedExpired(Room room, long token) {
        synchronized (room) {
            if (room.deleted || room.status != Status.FINISHED || room.finishedToken != token) {
                return;
            }
            room.deleted = true;
            rooms.remove(room.code, room);
            for (String member : List.copyOf(room.members)) {
                roomOf.remove(member, room.code);
                send(member, RoomView.none(clock.instant()));
            }
        }
    }

    /**
     * Caller holds the room's lock. Hands the finished game to the recorder (which only queues the write), at most once
     * per game. People who left mid-game are in {@code game.players()} too, and count as having lost.
     */
    private void recordFinished(Room room) {
        if (room.recorded || room.game == null || !room.game.isFinished()) {
            return;
        }
        room.recorded = true;
        recorder.finished(new GameResult(room.gameId, room.quick ? GameMode.QUICK : GameMode.ROOM, room.gameStartedAt,
                clock.instant(), room.game.chain().size(), room.game.players(), room.game.winner().orElse(null), null));
    }

    /** One player of {@link #createStarted}. */
    public record Entrant(String id, String nickname) {
    }

    /**
     * Quick match: opens a room with these players (the first is host) and starts the game at once, skipping the lobby.
     * Each player leaves their old room, if any.
     */
    public void createStarted(List<Entrant> entrants) {
        for (Entrant entrant : entrants) {
            exit(entrant.id());
        }
        Room room;
        do {
            room = new Room(codes.generate(rooms::containsKey));
        } while (rooms.putIfAbsent(room.code, room) != null);
        synchronized (room) {
            for (Entrant entrant : entrants) {
                addMember(room, entrant.id(), entrant.nickname());
            }
            room.hostId = entrants.getFirst().id();
            room.quick = true;
            begin(room);
        }
    }

    /** True if the player is in a room (any status). */
    public boolean isInRoom(String player) {
        return roomOf(player) != null;
    }

    /**
     * The player's last connection dropped. If they are in a room they are flagged away, the room is told, and after
     * {@link #RECONNECT_GRACE} they leave unless they came back. A second call while already away changes nothing.
     */
    public void markAway(String player) {
        Room room = roomOf(player);
        if (room == null) {
            return;
        }
        synchronized (room) {
            if (room.deleted || !room.members.contains(player) || room.away.containsKey(player)) {
                return;
            }
            long ticket = ++room.awayTickets;
            room.away.put(player, ticket);
            sendAll(room, null, null);
            scheduler.schedule(() -> graceExpired(room, player, ticket), clock.instant().plus(RECONNECT_GRACE));
        }
    }

    /** The player connected again: they are no longer away, and any grace timer becomes harmless. */
    public void markPresent(String player) {
        Room room = roomOf(player);
        if (room == null) {
            return;
        }
        synchronized (room) {
            if (!room.deleted && room.away.remove(player) != null) {
                sendAll(room, null, null);
            }
        }
    }

    /** Runs when the grace is over. Does nothing if the player came back (or left, or went away again) since. */
    private void graceExpired(Room room, String player, long ticket) {
        synchronized (room) {
            Long current = room.away.get(player);
            if (room.deleted || current == null || current != ticket) {
                return;
            }
            exit(player);
        }
    }

    /** A member sends a word. Everyone gets the new view; only the sender gets the rejection reason if it didn't count. */
    public void play(String player, String text) {
        Room room = roomOf(player);
        if (room == null) {
            fail(player, "NOT_IN_ROOM");
            return;
        }
        synchronized (room) {
            if (room.deleted || room.status != Status.PLAYING) {
                fail(player, "NOT_PLAYING");
                return;
            }
            String word = text == null ? "" : text;
            PlayResult result = room.game.play(player, word, clock.instant());
            Rejection rejection = switch (result) {
                case PlayResult.Accepted _ -> null;
                case PlayResult.Rejected rejected -> new Rejection(word, Reason.valueOf(rejected.reason().name()));
                case PlayResult.NotYourTurn _ -> new Rejection(word, Reason.NOT_YOUR_TURN);
                case PlayResult.TooLate _ -> new Rejection(word, Reason.TOO_LATE);
                case PlayResult.GameOver _ -> new Rejection(word, Reason.GAME_OVER);
            };
            if (room.game.isFinished()) {
                finish(room);
            }
            sendAll(room, player, rejection);
            if (rejection == null) {
                afterTurnChange(room);
            }
        }
    }

    /** Sends the current view again (e.g. after the page reloaded), or the "in no room" view. */
    public void resend(String player) {
        Room room = roomOf(player);
        if (room == null) {
            send(player, RoomView.none(clock.instant()));
            return;
        }
        synchronized (room) {
            if (room.deleted) {
                send(player, RoomView.none(clock.instant()));
            } else {
                send(player, viewFor(room, null));
            }
        }
    }

    private Room roomOf(String player) {
        String code = roomOf.get(player);
        return code == null ? null : rooms.get(code);
    }

    private String joinProblem(Room room) {
        synchronized (room) {
            if (room.deleted) {
                return "ROOM_NOT_FOUND";
            }
            if (room.status != Status.LOBBY) {
                return "ROOM_STARTED";
            }
            return room.members.size() >= MAX_PLAYERS ? "ROOM_FULL" : null;
        }
    }

    /** Caller holds the room's lock. */
    private void addMember(Room room, String player, String nickname) {
        room.members.add(player);
        room.names.put(player, nickname);
        roomOf.put(player, room.code);
    }

    /** A turn began (or may have): set the timer for the current player. Old timers are harmless, see {@link #timeOut}. */
    private void afterTurnChange(Room room) {
        if (room.status != Status.PLAYING || room.game.isFinished()) {
            return;
        }
        Game game = room.game;
        scheduler.schedule(() -> timeOut(room, game), game.deadline().plus(GameRules.STANDARD.grace()));
    }

    /**
     * Runs at deadline + grace. Does nothing if a word arrived in time (the deadline has moved on), or if the game was
     * replaced by a rematch since the timer was set.
     */
    private void timeOut(Room room, Game game) {
        synchronized (room) {
            if (room.deleted || room.game != game || room.status != Status.PLAYING) {
                return;
            }
            if (game.timeOut(clock.instant()).isPresent()) {
                if (game.isFinished()) {
                    finish(room);
                }
                sendAll(room, null, null);
                afterTurnChange(room);
            }
        }
    }

    /** Caller holds the room's lock. */
    private void sendAll(Room room, String requester, Rejection rejection) {
        room.seq++;
        for (String member : List.copyOf(room.members)) {
            send(member, viewFor(room, member.equals(requester) ? rejection : null));
        }
    }

    /** Caller holds the room's lock. */
    private RoomView viewFor(Room room, Rejection rejection) {
        Game game = room.game;
        List<String> ids = game == null ? List.copyOf(room.members) : game.players();
        List<Member> players = ids.stream().map(id -> new Member(id, room.names.get(id),
                game != null && (game.isOut(id) || !room.members.contains(id)), room.away.containsKey(id))).toList();
        boolean playing = room.status == Status.PLAYING;
        return new RoomView(room.code, room.status, room.hostId, players,
                game == null ? List.of() : game.chain().stream().map(Word::toString).toList(),
                playing ? game.currentPlayer() : null, playing ? game.deadline() : null, clock.instant(),
                game == null ? null : game.winner().orElse(null), rejection, null, room.seq);
    }

    private void fail(String player, String error) {
        send(player, RoomView.failed(error, clock.instant()));
    }

    private void send(String player, RoomView view) {
        messages.convertAndSendToUser(player, DESTINATION, view);
    }
}
