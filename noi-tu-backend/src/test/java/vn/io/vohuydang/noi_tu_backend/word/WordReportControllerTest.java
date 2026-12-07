package vn.io.vohuydang.noi_tu_backend.word;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.server.ResponseStatusException;

import vn.io.vohuydang.noi_tu_backend.SecurityConfig;
import vn.io.vohuydang.noi_tu_backend.player.PlayerPrincipal;
import vn.io.vohuydang.noi_tu_backend.player.PlayerTokenIntrospector;
import vn.io.vohuydang.noi_tu_backend.player.ProviderLoginSuccessHandler;

@WebMvcTest(WordReportController.class)
@Import(SecurityConfig.class)
class WordReportControllerTest {

    private static final UUID ME = UUID.fromString("3f2a9c1e-0000-4000-8000-000000000001");

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private WordReportService service;

    @MockitoBean
    private PlayerTokenIntrospector introspector;

    @MockitoBean
    private ProviderLoginSuccessHandler providerLoginSuccess;

    private org.springframework.test.web.servlet.assertj.MvcTestResult post(String token, String json) {
        var request = mvc.post().uri("/api/words/reports").contentType(MediaType.APPLICATION_JSON).content(json);
        if (token != null) {
            request = request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return request.exchange();
    }

    @Test
    void needsAToken() {
        assertThat(post(null, "{\"text\":\"từ mới\"}")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void answers204() {
        given(introspector.introspect("good")).willReturn(new PlayerPrincipal(ME, "Huy"));

        assertThat(post("good", "{\"text\":\"từ mới\",\"note\":\"có trong từ điển\"}")).hasStatus(HttpStatus.NO_CONTENT);
        verify(service).report(ME, "từ mới", "có trong từ điển");
    }

    @Test
    void theLimitComesBackAs429WithAProblemDetail() {
        given(introspector.introspect("good")).willReturn(new PlayerPrincipal(ME, "Huy"));
        willThrow(new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "slow down"))
                .given(service).report(ME, "từ mới", null);

        assertThat(post("good", "{\"text\":\"từ mới\"}")).hasStatus(HttpStatus.TOO_MANY_REQUESTS)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }
}
