package vn.io.vohuydang.noi_tu_backend.match;

import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.stereotype.Controller;

import vn.io.vohuydang.noi_tu_backend.player.PlayerPrincipal;

/** STOMP handlers for quick match. Answers come back as a {@link MatchView} on {@code /user/queue/match}. */
@Controller
class MatchController {

    private final MatchQueue queue;

    MatchController(MatchQueue queue) {
        this.queue = queue;
    }

    @MessageMapping("/match/join")
    void join(PlayerPrincipal player) {
        queue.join(player.getName(), player.nickname());
    }

    @MessageMapping("/match/cancel")
    void cancel(PlayerPrincipal player) {
        queue.cancel(player.getName());
    }

    @MessageMapping("/match/state")
    void state(PlayerPrincipal player) {
        queue.resend(player.getName());
    }
}
