package vn.io.vohuydang.noi_tu_backend.match;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;

import vn.io.vohuydang.noi_tu_backend.game.Difficulty;
import vn.io.vohuydang.noi_tu_backend.game.SoloGames;
import vn.io.vohuydang.noi_tu_backend.room.Rooms;
import vn.io.vohuydang.noi_tu_backend.room.Rooms.Entrant;

/**
 * Quick match: players wait here until a second one arrives (then both get a started room) or {@link #BACKFILL_AFTER}
 * passes (then they get a solo game against the easy bot, so nobody waits forever).
 *
 * <p>One lock, the queue itself, guards the waiting list: joining, cancelling, pairing and the timers all run inside
 * {@code synchronized (this)}, so a player can never be paired twice or with themself. The lock order is always
 * queue, then room ({@link Rooms} never calls back here), so there is no deadlock. Timers carry a ticket and do nothing
 * if the player's entry has changed since (cancelled, paired, queued again): a stale timer is harmless.
 */
@Service
public class MatchQueue {

    static final String DESTINATION = "/queue/match";
    static final Duration BACKFILL_AFTER = Duration.ofSeconds(10);

    /** One waiting player. {@code ticket} identifies this stay in the queue; {@code awayTicket} a dropped connection. */
    private static final class Entry {
        final String nickname;
        final Instant joinedAt;
        final long ticket;
        Long awayTicket;

        Entry(String nickname, Instant joinedAt, long ticket) {
            this.nickname = nickname;
            this.joinedAt = joinedAt;
            this.ticket = ticket;
        }
    }

    private final Rooms rooms;
    private final SoloGames solo;
    private final SimpMessageSendingOperations messages;
    private final TaskScheduler scheduler;
    private final Clock clock;
    /** In arrival order; guarded by {@code this}. */
    private final Map<String, Entry> waiting = new LinkedHashMap<>();
    private long tickets;

    MatchQueue(Rooms rooms, SoloGames solo, SimpMessageSendingOperations messages,
            @Qualifier("gameScheduler") TaskScheduler scheduler, Clock clock) {
        this.rooms = rooms;
        this.solo = solo;
        this.messages = messages;
        this.scheduler = scheduler;
        this.clock = clock;
    }

    /** Joins the queue, or pairs with the player already waiting. Ignored (status resent) if in a room or already queued. */
    public synchronized void join(String player, String nickname) {
        if (waiting.containsKey(player) || rooms.isInRoom(player)) {
            resend(player);
            return;
        }
        Map.Entry<String, Entry> opponent = waiting.entrySet().stream()
                .filter(e -> e.getValue().awayTicket == null).findFirst().orElse(null);
        if (opponent != null) {
            waiting.remove(opponent.getKey());
            rooms.createStarted(List.of(new Entrant(opponent.getKey(), opponent.getValue().nickname),
                    new Entrant(player, nickname)));
            send(opponent.getKey(), MatchView.MATCHED_ROOM);
            send(player, MatchView.MATCHED_ROOM);
            return;
        }
        Entry entry = new Entry(nickname, clock.instant(), ++tickets);
        waiting.put(player, entry);
        send(player, MatchView.SEARCHING);
        scheduler.schedule(() -> backfill(player, entry.ticket), entry.joinedAt.plus(BACKFILL_AFTER));
    }

    /** Leaves the queue. Always answers IDLE. */
    public synchronized void cancel(String player) {
        waiting.remove(player);
        send(player, MatchView.IDLE);
    }

    /** Sends the current status: SEARCHING if queued, MATCHED_ROOM if in a room, MATCHED_BOT if in an unfinished solo game, otherwise IDLE. */
    public synchronized void resend(String player) {
        send(player, waiting.containsKey(player) ? MatchView.SEARCHING
                : rooms.isInRoom(player) ? MatchView.MATCHED_ROOM
                : solo.hasActiveGame(player) ? MatchView.MATCHED_BOT : MatchView.IDLE);
    }

    /** The player's last connection dropped: they leave the queue unless they are back within the reconnect grace. */
    public synchronized void markAway(String player) {
        Entry entry = waiting.get(player);
        if (entry == null || entry.awayTicket != null) {
            return;
        }
        long awayTicket = ++tickets;
        entry.awayTicket = awayTicket;
        scheduler.schedule(() -> graceExpired(player, entry.ticket, awayTicket),
                clock.instant().plus(Rooms.RECONNECT_GRACE));
    }

    /** The player is back. If their wait ran out while they were away, the bot game starts now. */
    public synchronized void markPresent(String player) {
        Entry entry = waiting.get(player);
        if (entry == null || entry.awayTicket == null) {
            return;
        }
        entry.awayTicket = null;
        if (!clock.instant().isBefore(entry.joinedAt.plus(BACKFILL_AFTER))) {
            backfill(player, entry.ticket);
        } else {
            send(player, MatchView.SEARCHING);
        }
    }

    /** Nobody came in time. An away player is skipped here: {@link #markPresent} or the grace timer settles them. */
    private synchronized void backfill(String player, long ticket) {
        Entry entry = waiting.get(player);
        if (entry == null || entry.ticket != ticket || entry.awayTicket != null) {
            return;
        }
        waiting.remove(player);
        solo.start(player, Difficulty.EASY);
        send(player, MatchView.MATCHED_BOT);
    }

    private synchronized void graceExpired(String player, long ticket, long awayTicket) {
        Entry entry = waiting.get(player);
        if (entry != null && entry.ticket == ticket && entry.awayTicket != null && entry.awayTicket == awayTicket) {
            waiting.remove(player);
        }
    }

    private void send(String player, MatchView view) {
        messages.convertAndSendToUser(player, DESTINATION, view);
    }
}
