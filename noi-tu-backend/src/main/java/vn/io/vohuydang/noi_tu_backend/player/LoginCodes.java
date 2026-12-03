package vn.io.vohuydang.noi_tu_backend.player;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * One-time codes that carry a verified provider account from the backend's redirect to the page, which then
 * signs in with it or adds it to its guest. Nothing secret ever appears in a URL.
 * Kept in memory: a code lives 60 seconds and there is one server. With several servers this would move to the database or Redis.
 */
@Component
class LoginCodes {

    static final Duration LIFETIME = Duration.ofSeconds(60);

    private record Pending(VerifiedLogin login, Instant expiresAt) {
    }

    private final Map<String, Pending> pending = new ConcurrentHashMap<>();
    private final Clock clock;

    LoginCodes(Clock clock) {
        this.clock = clock;
    }

    String issue(VerifiedLogin login) {
        Instant now = clock.instant();
        pending.values().removeIf(code -> code.expiresAt().isBefore(now));
        String code = Tokens.newToken();
        pending.put(code, new Pending(login, now.plus(LIFETIME)));
        return code;
    }

    /** The account the code was issued for, once. Unknown, used or expired codes give empty. */
    Optional<VerifiedLogin> redeem(String code) {
        Pending found = pending.remove(code);
        if (found == null || clock.instant().isAfter(found.expiresAt())) {
            return Optional.empty();
        }
        return Optional.of(found.login());
    }
}
