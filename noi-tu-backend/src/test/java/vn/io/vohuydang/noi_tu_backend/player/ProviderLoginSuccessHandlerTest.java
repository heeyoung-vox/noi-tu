package vn.io.vohuydang.noi_tu_backend.player;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;

class ProviderLoginSuccessHandlerTest {

    private final PlayerService playerService = mock(PlayerService.class);
    private final ProviderLoginSuccessHandler handler =
            new ProviderLoginSuccessHandler(playerService, "https://noitu.example");

    @Test
    void sendsTheBrowserBackToThePageWithAOneTimeCodeAndEndsTheSession() throws Exception {
        DefaultOAuth2User user = new DefaultOAuth2User(List.of(), Map.of("sub", "1098765", "name", "Võ Huy Đặng"), "sub");
        given(playerService.startProviderSignIn("google", "1098765", "Võ Huy Đặng")).willReturn("one-time-code");
        MockHttpSession session = new MockHttpSession();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, new OAuth2AuthenticationToken(user, List.of(), "google"));

        assertThat(response.getRedirectedUrl()).isEqualTo("https://noitu.example/#login=one-time-code");
        assertThat(session.isInvalid()).isTrue();
    }
}
