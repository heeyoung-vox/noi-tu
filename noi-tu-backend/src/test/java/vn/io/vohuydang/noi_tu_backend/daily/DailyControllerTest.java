package vn.io.vohuydang.noi_tu_backend.daily;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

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
import vn.io.vohuydang.noi_tu_backend.game.SoloGames;
import vn.io.vohuydang.noi_tu_backend.player.PlayerPrincipal;
import vn.io.vohuydang.noi_tu_backend.player.PlayerTokenIntrospector;
import vn.io.vohuydang.noi_tu_backend.player.ProviderLoginSuccessHandler;

@WebMvcTest(DailyController.class)
@Import(SecurityConfig.class)
class DailyControllerTest {

    private static final UUID ME = UUID.fromString("3f2a9c1e-0000-4000-8000-000000000001");

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private DailyService daily;

    @MockitoBean
    private DailyChallenge challenge;

    @MockitoBean
    private SoloGames soloGames;

    @MockitoBean
    private PlayerTokenIntrospector introspector;

    @MockitoBean
    private ProviderLoginSuccessHandler providerLoginSuccess;

    @Test
    void needsAToken() {
        assertThat(mvc.get().uri("/api/daily")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void returnsTodaysChallengeInTheDocumentedShape() {
        given(introspector.introspect("good")).willReturn(new PlayerPrincipal(ME, "Huy"));
        given(daily.today(ME)).willReturn(new DailyView("2026-12-04", "hòa bình", null,
                List.of(new DailyView.Entry(1, "Lan", 12))));

        assertThat(mvc.get().uri("/api/daily").header(HttpHeaders.AUTHORIZATION, "Bearer good"))
                .hasStatusOk().bodyJson().isStrictlyEqualTo("""
                        {"date": "2026-12-04", "startWord": "hòa bình", "bestLength": null,
                         "leaderboard": [{"rank": 1, "nickname": "Lan", "length": 12}]}
                        """);
    }
}
