package vn.io.vohuydang.noi_tu_backend.game;

import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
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

    /** The body of /app/solo/start; it may be missing, which means easy. */
    record StartRequest(Difficulty difficulty) {
    }

    private final SoloGames soloGames;

    GameController(SoloGames soloGames) {
        this.soloGames = soloGames;
    }

    @MessageMapping("/solo/start")
    void start(@Payload(required = false) StartRequest request, PlayerPrincipal player) {
        Difficulty difficulty = request == null || request.difficulty() == null ? Difficulty.EASY : request.difficulty();
        soloGames.start(player.getName(), difficulty);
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
