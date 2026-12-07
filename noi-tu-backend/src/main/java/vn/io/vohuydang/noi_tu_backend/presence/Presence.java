package vn.io.vohuydang.noi_tu_backend.presence;

import java.security.Principal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;

import vn.io.vohuydang.noi_tu_backend.game.SoloGames;
import vn.io.vohuydang.noi_tu_backend.match.MatchQueue;
import vn.io.vohuydang.noi_tu_backend.room.Rooms;

/**
 * Knows who is connected. A player may have several STOMP sessions (two tabs), so they are only "away" when the last
 * one closes, and "present" again when the first new one opens. Those two moments are passed to {@link Rooms} and
 * {@link MatchQueue}, which decide what away means for them. One lock keeps a quick disconnect/connect pair (a page
 * reload) in order.
 */
@Component
public class Presence {

    private final Rooms rooms;
    private final MatchQueue queue;
    private final SoloGames solo;
    /** Player id to their open session ids; a player with no entry is away. */
    private final Map<String, Set<String>> sessions = new HashMap<>();

    Presence(Rooms rooms, MatchQueue queue, SoloGames solo) {
        this.rooms = rooms;
        this.queue = queue;
        this.solo = solo;
    }

    @EventListener
    void onConnected(SessionConnectedEvent event) {
        String player = name(event.getUser());
        if (player == null) {
            return;
        }
        String sessionId = StompHeaderAccessor.wrap(event.getMessage()).getSessionId();
        connected(player, sessionId);
    }

    @EventListener
    void onDisconnect(SessionDisconnectEvent event) {
        String player = name(event.getUser());
        if (player == null) {
            return;
        }
        disconnected(player, event.getSessionId());
    }

    synchronized void connected(String player, String sessionId) {
        Set<String> open = sessions.computeIfAbsent(player, p -> new HashSet<>());
        boolean wasAway = open.isEmpty();
        open.add(sessionId);
        if (wasAway) {
            rooms.markPresent(player);
            queue.markPresent(player);
            solo.markPresent(player);
        }
    }

    synchronized void disconnected(String player, String sessionId) {
        Set<String> open = sessions.get(player);
        if (open == null || !open.remove(sessionId) || !open.isEmpty()) {
            return;
        }
        sessions.remove(player);
        rooms.markAway(player);
        queue.markAway(player);
        solo.markAway(player);
    }

    private static String name(Principal user) {
        return user == null ? null : user.getName();
    }
}
