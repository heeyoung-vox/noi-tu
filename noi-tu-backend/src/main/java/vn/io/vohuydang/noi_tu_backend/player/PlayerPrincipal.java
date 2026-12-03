package vn.io.vohuydang.noi_tu_backend.player;

import java.security.Principal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;

/**
 * The signed-in player. For an HTTP request Spring Security holds it, and controllers get it with
 * {@code @AuthenticationPrincipal}. For a WebSocket connection it is the session's user, so STOMP handlers get it as a
 * parameter and messages can be sent to one player. {@link #getName()} (the player id) is the name used for that.
 */
public record PlayerPrincipal(UUID id, String nickname) implements OAuth2AuthenticatedPrincipal, Principal {

    @Override
    public Map<String, Object> getAttributes() {
        return Map.of("id", id, "nickname", nickname);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of();
    }

    @Override
    public String getName() {
        return id.toString();
    }
}
