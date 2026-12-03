package vn.io.vohuydang.noi_tu_backend.player;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;

/** The signed-in player, as Spring Security holds it for the current request. Controllers get it with {@code @AuthenticationPrincipal}. */
public record PlayerPrincipal(UUID id, String nickname) implements OAuth2AuthenticatedPrincipal {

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
