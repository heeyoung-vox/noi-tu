package vn.io.vohuydang.noi_tu_backend.player;

import java.io.IOException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * Runs when Spring Security has finished the OAuth dance with a provider and verified who the user is.
 * Instead of keeping a server-side login session, it hands over to our own tokens: it sends the browser back
 * to the page with a one-time code in the URL fragment.
 */
@Component
public class ProviderLoginSuccessHandler implements AuthenticationSuccessHandler {

    private final PlayerService playerService;
    private final String frontendUrl;

    ProviderLoginSuccessHandler(PlayerService playerService, @Value("${app.frontend-url}") String frontendUrl) {
        this.playerService = playerService;
        this.frontendUrl = frontendUrl;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
            Authentication authentication) throws IOException {
        OAuth2AuthenticationToken login = (OAuth2AuthenticationToken) authentication;
        String code = playerService.startProviderSignIn(
                login.getAuthorizedClientRegistrationId(),
                login.getName(),
                login.getPrincipal().getAttribute("name"));

        // The session only held the OAuth "state" between the redirect to the provider and the callback.
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        // A fragment (#) is never sent to a server, so the code stays out of access logs and Referer headers.
        response.sendRedirect(frontendUrl + "/#login=" + code);
    }
}
