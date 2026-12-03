package vn.io.vohuydang.noi_tu_backend.player;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * One-time codes that carry a provider sign-in from the backend's redirect to the page, which swaps the code
 * for a real token with a POST. The token itself never appears in a URL.
 * Kept in memory: a code lives 60 seconds and there is one server. With several servers this would move to the database or Redis.
 */
@Component
class LoginCodes {

    static final Duration LIFETIME = Duration.ofSeconds(60);

    private record Pending(UUID playerId, Instant expiresAt) {
    }

    private final Map<String, Pending> pending = new ConcurrentHashMap<>();
    private final Clock clock;

    LoginCodes(Clock clock) {
        this.clock = clock;
    }

    String issue(UUID playerId) {
        Instant now = clock.instant();
        pending.values().removeIf(code -> code.expiresAt().isBefore(now));
        String code = Tokens.newToken();
        pending.put(code, new Pending(playerId, now.plus(LIFETIME)));
        return code;
    }

    /** The player the code was issued for, once. Unknown, used or expired codes give empty. */
    Optional<UUID> redeem(String code) {
        Pending found = pending.remove(code);
        if (found == null || clock.instant().isAfter(found.expiresAt())) {
            return Optional.empty();
        }
        return Optional.of(found.playerId());
    }
}
