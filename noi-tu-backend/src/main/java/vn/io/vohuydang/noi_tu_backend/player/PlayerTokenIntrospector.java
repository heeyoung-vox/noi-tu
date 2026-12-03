package vn.io.vohuydang.noi_tu_backend.player;

import org.springframework.security.oauth2.server.resource.introspection.BadOpaqueTokenException;
import org.springframework.security.oauth2.server.resource.introspection.OpaqueTokenIntrospector;
import org.springframework.stereotype.Component;

/**
 * Tells Spring Security who a bearer token belongs to. Spring reads the {@code Authorization: Bearer} header,
 * calls this, and answers 401 itself if it throws. Our tokens are looked up in our own database,
 * not sent to a remote introspection endpoint.
 */
@Component
public class PlayerTokenIntrospector implements OpaqueTokenIntrospector {

    private final PlayerService playerService;

    PlayerTokenIntrospector(PlayerService playerService) {
        this.playerService = playerService;
    }

    @Override
    public PlayerPrincipal introspect(String token) {
        return playerService.findByToken(token)
                .map(player -> new PlayerPrincipal(player.getId(), player.getNickname()))
                .orElseThrow(() -> new BadOpaqueTokenException("Unknown or revoked token"));
    }
}
