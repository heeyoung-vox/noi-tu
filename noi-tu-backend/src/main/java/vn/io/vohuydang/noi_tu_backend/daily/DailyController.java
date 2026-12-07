package vn.io.vohuydang.noi_tu_backend.daily;

import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import vn.io.vohuydang.noi_tu_backend.game.SoloGames;
import vn.io.vohuydang.noi_tu_backend.player.PlayerPrincipal;

/**
 * The daily challenge: today's word and leaderboard over HTTP, and the game itself over STOMP. The game is an ordinary
 * solo game against the easy bot (same {@code /user/queue/solo} views and {@code /app/solo/play}); only its start differs.
 */
@Controller
class DailyController {

    private final DailyService daily;
    private final DailyChallenge challenge;
    private final SoloGames soloGames;

    DailyController(DailyService daily, DailyChallenge challenge, SoloGames soloGames) {
        this.daily = daily;
        this.challenge = challenge;
        this.soloGames = soloGames;
    }

    @GetMapping("/api/daily")
    @ResponseBody
    DailyView view(@AuthenticationPrincipal PlayerPrincipal me) {
        return daily.today(me.id());
    }

    /** Starts today's challenge: the chain opens with today's word, already played by the bot. No body. */
    @MessageMapping("/daily/start")
    void start(PlayerPrincipal player) {
        var date = challenge.today();
        soloGames.startDaily(player.getName(), challenge.startWord(date), date);
    }
}
