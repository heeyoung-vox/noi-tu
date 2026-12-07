package vn.io.vohuydang.noi_tu_backend.history;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import vn.io.vohuydang.noi_tu_backend.history.RatingService.LeaderboardRow;
import vn.io.vohuydang.noi_tu_backend.history.RatingService.MyRating;
import vn.io.vohuydang.noi_tu_backend.player.PlayerPrincipal;

/** Read-only endpoints for history and rating. All need a token (anything not listed in SecurityConfig does). */
@RestController
class HistoryController {

    private final HistoryService history;
    private final RatingService ratings;

    HistoryController(HistoryService history, RatingService ratings) {
        this.history = history;
        this.ratings = ratings;
    }

    /** The caller's finished games, newest first. Out-of-range page and size are clamped, not rejected. */
    @GetMapping("/api/me/history")
    HistoryPage history(@AuthenticationPrincipal PlayerPrincipal me, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return history.page(me.id(), page, size);
    }

    @GetMapping("/api/me/rating")
    MyRating rating(@AuthenticationPrincipal PlayerPrincipal me) {
        return ratings.of(me.id());
    }

    @GetMapping("/api/leaderboard/rating")
    List<LeaderboardRow> leaderboard() {
        return ratings.leaderboard();
    }
}
