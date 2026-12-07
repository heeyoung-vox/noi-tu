package vn.io.vohuydang.noi_tu_backend.room;

import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import vn.io.vohuydang.noi_tu_backend.game.Game;
import vn.io.vohuydang.noi_tu_backend.room.RoomView.Status;

/**
 * One room's state. Plain data with no behaviour: {@link Rooms} changes it, always inside {@code synchronized (room)}.
 */
final class Room {

    final String code;
    /** Who is in the room now, in join order. */
    final Set<String> members = new LinkedHashSet<>();
    /** Nicknames of everyone in the current round, including people who left mid-game (they stay listed as out). */
    final Map<String, String> names = new HashMap<>();
    String hostId;
    Status status = Status.LOBBY;
    /** Null in the lobby. */
    Game game;
    /** Set when the last member leaves; a timer or a late request that still holds the room must ignore it. */
    boolean deleted;
    /** Counts changes; sent in every {@link RoomView} so pages can drop stale views. */
    long seq;
    /** Members whose connection dropped, each with a ticket: a grace timer only acts if its ticket is still the current one. */
    final Map<String, Long> away = new HashMap<>();
    long awayTickets;
    /** True if the room came from quick match: its games are rated. */
    boolean quick;
    /** Identifies the current game for the history; new for every game, so a rematch is a separate record. */
    String gameId;
    Instant gameStartedAt;
    /** Set once the current game was handed to the recorder, so no code path can record it twice. */
    boolean recorded;
    /** Counts finishes (a rematch finishes again); a cleanup timer only acts if its ticket is the latest. */
    long finishedToken;

    Room(String code) {
        this.code = code;
    }
}
