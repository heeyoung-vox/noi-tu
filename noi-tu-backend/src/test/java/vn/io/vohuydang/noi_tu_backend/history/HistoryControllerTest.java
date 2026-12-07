package vn.io.vohuydang.noi_tu_backend.history;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import vn.io.vohuydang.noi_tu_backend.SecurityConfig;
import vn.io.vohuydang.noi_tu_backend.history.RatingService.LeaderboardRow;
import vn.io.vohuydang.noi_tu_backend.history.RatingService.MyRating;
import vn.io.vohuydang.noi_tu_backend.player.PlayerPrincipal;
import vn.io.vohuydang.noi_tu_backend.player.PlayerTokenIntrospector;
import vn.io.vohuydang.noi_tu_backend.player.ProviderLoginSuccessHandler;

@WebMvcTest(HistoryController.class)
@Import(SecurityConfig.class)
class HistoryControllerTest {

    private static final UUID ME = UUID.fromString("3f2a9c1e-0000-4000-8000-000000000001");
    private static final UUID GAME = UUID.fromString("3f2a9c1e-0000-4000-8000-0000000000aa");

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private HistoryService history;

    @MockitoBean
    private RatingService ratings;

    @MockitoBean
    private PlayerTokenIntrospector introspector;

    @MockitoBean
    private ProviderLoginSuccessHandler providerLoginSuccess;

    private void signIn() {
        given(introspector.introspect("good")).willReturn(new PlayerPrincipal(ME, "Huy"));
    }

    @Test
    void historyIsDeniedWithoutAToken() {
        assertThat(mvc.get().uri("/api/me/history")).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mvc.get().uri("/api/me/rating")).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mvc.get().uri("/api/leaderboard/rating")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void returnsTheCallersPageInTheDocumentedShape() {
        signIn();
        given(history.page(ME, 1, 10)).willReturn(new HistoryPage(List.of(new HistoryItem(GAME, GameMode.QUICK,
                Instant.parse("2026-12-04T10:00:00Z"), "WON", 9, List.of("Rival"), 16),
                new HistoryItem(GAME, GameMode.SOLO, Instant.parse("2026-12-03T10:00:00Z"), "LOST", 3, List.of(), null)),
                true));

        assertThat(mvc.get().uri("/api/me/history").param("page", "1").param("size", "10")
                .header(HttpHeaders.AUTHORIZATION, "Bearer good"))
                .hasStatusOk()
                .bodyJson().isStrictlyEqualTo("""
                        {"items": [
                          {"id": "3f2a9c1e-0000-4000-8000-0000000000aa", "mode": "QUICK", "endedAt": "2026-12-04T10:00:00Z",
                           "result": "WON", "words": 9, "opponents": ["Rival"], "ratingChange": 16},
                          {"id": "3f2a9c1e-0000-4000-8000-0000000000aa", "mode": "SOLO", "endedAt": "2026-12-03T10:00:00Z",
                           "result": "LOST", "words": 3, "opponents": [], "ratingChange": null}],
                         "hasMore": true}
                        """);
    }

    @Test
    void defaultsToPageZeroSizeTwenty() {
        signIn();
        given(history.page(ME, 0, 20)).willReturn(new HistoryPage(List.of(), false));

        assertThat(mvc.get().uri("/api/me/history").header(HttpHeaders.AUTHORIZATION, "Bearer good"))
                .hasStatusOk().bodyJson().isStrictlyEqualTo("""
                        {"items": [], "hasMore": false}
                        """);
        verify(history).page(ME, 0, 20);
    }

    @Test
    void returnsTheRatingAndTheLeaderboard() {
        signIn();
        given(ratings.of(ME)).willReturn(new MyRating(1016, 1));
        given(ratings.leaderboard()).willReturn(List.of(new LeaderboardRow(1, "Huy", 1016)));

        assertThat(mvc.get().uri("/api/me/rating").header(HttpHeaders.AUTHORIZATION, "Bearer good"))
                .hasStatusOk().bodyJson().isStrictlyEqualTo("""
                        {"rating": 1016, "games": 1}
                        """);
        assertThat(mvc.get().uri("/api/leaderboard/rating").header(HttpHeaders.AUTHORIZATION, "Bearer good"))
                .hasStatusOk().bodyJson().isStrictlyEqualTo("""
                        [{"rank": 1, "nickname": "Huy", "rating": 1016}]
                        """);
    }
}
