package vn.io.vohuydang.noi_tu_backend.player;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;

class ProviderLoginSuccessHandlerTest {

    private final LoginCodes loginCodes = new LoginCodes(Clock.fixed(Instant.parse("2026-12-03T10:00:00Z"), ZoneOffset.UTC));
    private final ProviderLoginSuccessHandler handler = new ProviderLoginSuccessHandler(loginCodes, "https://noitu.example");

    @Test
    void sendsTheBrowserBackToThePageWithAOneTimeCodeForTheVerifiedAccountAndEndsTheSession() throws Exception {
        DefaultOAuth2User user = new DefaultOAuth2User(List.of(), Map.of("sub", "1098765", "name", "Võ Huy Đặng"), "sub");
        MockHttpSession session = new MockHttpSession();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, new OAuth2AuthenticationToken(user, List.of(), "google"));

        assertThat(response.getRedirectedUrl()).startsWith("https://noitu.example/#login=");
        String code = response.getRedirectedUrl().substring("https://noitu.example/#login=".length());
        assertThat(loginCodes.redeem(code)).contains(new VerifiedLogin("google", "1098765", "Võ Huy Đặng"));
        assertThat(session.isInvalid()).isTrue();
    }
}
