package vn.io.vohuydang.noi_tu_backend.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import java.util.Map;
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

import vn.io.vohuydang.noi_tu_backend.SecurityConfig;
import vn.io.vohuydang.noi_tu_backend.player.PlayerPrincipal;
import vn.io.vohuydang.noi_tu_backend.player.PlayerTokenIntrospector;
import vn.io.vohuydang.noi_tu_backend.player.ProviderLoginSuccessHandler;

@WebMvcTest(EventController.class)
@Import(SecurityConfig.class)
class EventControllerTest {

    private static final UUID ME = UUID.fromString("3f2a9c1e-0000-4000-8000-000000000001");

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private EventService events;

    @MockitoBean
    private PlayerTokenIntrospector introspector;

    @MockitoBean
    private ProviderLoginSuccessHandler providerLoginSuccess;

    @Test
    void needsAToken() {
        assertThat(mvc.post().uri("/api/events").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"share_clicked\"}")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void answers204AndPassesTheEventOn() {
        given(introspector.introspect("good")).willReturn(new PlayerPrincipal(ME, "Huy"));

        assertThat(mvc.post().uri("/api/events").header(HttpHeaders.AUTHORIZATION, "Bearer good")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"share_clicked\",\"props\":{\"where\":\"result\"}}"))
                .hasStatus(HttpStatus.NO_CONTENT);
        verify(events).recordFromClient(ME, "share_clicked", Map.of("where", "result"));
    }

    @Test
    void aMissingNameIsA400() {
        given(introspector.introspect("good")).willReturn(new PlayerPrincipal(ME, "Huy"));

        assertThat(mvc.post().uri("/api/events").header(HttpHeaders.AUTHORIZATION, "Bearer good")
                .contentType(MediaType.APPLICATION_JSON).content("{\"props\":{}}"))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }
}
