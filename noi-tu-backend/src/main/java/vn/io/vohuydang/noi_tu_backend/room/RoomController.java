package vn.io.vohuydang.noi_tu_backend.room;

import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.stereotype.Controller;

import vn.io.vohuydang.noi_tu_backend.player.PlayerPrincipal;

/**
 * STOMP handlers for rooms. The page sends to {@code /app/room/...}; every answer comes back as a {@link RoomView}
 * on {@code /user/queue/room}, sent by {@link Rooms}.
 */
@Controller
class RoomController {

    record JoinRequest(String code) {
    }

    record PlayRequest(String text) {
    }

    private final Rooms rooms;

    RoomController(Rooms rooms) {
        this.rooms = rooms;
    }

    @MessageMapping("/room/create")
    void create(PlayerPrincipal player) {
        rooms.create(player.getName(), player.nickname());
    }

    @MessageMapping("/room/join")
    void join(JoinRequest request, PlayerPrincipal player) {
        rooms.join(player.getName(), player.nickname(), request.code());
    }

    @MessageMapping("/room/leave")
    void leave(PlayerPrincipal player) {
        rooms.leave(player.getName());
    }

    /** Host only. Also starts a rematch when the game is finished. */
    @MessageMapping("/room/start")
    void start(PlayerPrincipal player) {
        rooms.start(player.getName());
    }

    @MessageMapping("/room/play")
    void play(PlayRequest request, PlayerPrincipal player) {
        rooms.play(player.getName(), request.text());
    }

    @MessageMapping("/room/state")
    void state(PlayerPrincipal player) {
        rooms.resend(player.getName());
    }
}
