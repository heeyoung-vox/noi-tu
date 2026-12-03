package vn.io.vohuydang.noi_tu_backend.game;

import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.stereotype.Controller;

import vn.io.vohuydang.noi_tu_backend.player.PlayerPrincipal;

/**
 * STOMP handlers for solo games. The page sends to {@code /app/solo/...}; answers always come back as a
 * {@link SoloView} on {@code /user/queue/solo}, sent by {@link SoloGames} (the bot and the timer send there too).
 */
@Controller
class GameController {

    record PlayRequest(String text) {
    }

    private final SoloGames soloGames;

    GameController(SoloGames soloGames) {
        this.soloGames = soloGames;
    }

    @MessageMapping("/solo/start")
    void start(PlayerPrincipal player) {
        soloGames.start(player.getName());
    }

    @MessageMapping("/solo/play")
    void play(PlayRequest request, PlayerPrincipal player) {
        soloGames.play(player.getName(), request.text());
    }

    /** The page asks for the current view again, e.g. after reconnecting. */
    @MessageMapping("/solo/state")
    void state(PlayerPrincipal player) {
        soloGames.resend(player.getName());
    }
}
