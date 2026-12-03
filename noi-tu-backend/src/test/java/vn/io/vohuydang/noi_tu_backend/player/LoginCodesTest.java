package vn.io.vohuydang.noi_tu_backend.player;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class LoginCodesTest {

    private static final Instant NOW = Instant.parse("2026-12-03T10:00:00Z");
    private static final UUID PLAYER = UUID.fromString("3f2a9c1e-0000-4000-8000-000000000001");

    private final Clock clock = mock(Clock.class);
    private final LoginCodes codes = new LoginCodes(clock);

    @Test
    void aCodeIsRedeemedOnceForThePlayerItWasIssuedFor() {
        given(clock.instant()).willReturn(NOW);
        String code = codes.issue(PLAYER);

        assertThat(code).hasSize(43);
        assertThat(codes.redeem(code)).contains(PLAYER);
        assertThat(codes.redeem(code)).isEmpty();
    }

    @Test
    void aCodeExpiresAfterSixtySeconds() {
        given(clock.instant()).willReturn(NOW);
        String fresh = codes.issue(PLAYER);
        String stale = codes.issue(PLAYER);

        given(clock.instant()).willReturn(NOW.plus(LoginCodes.LIFETIME));
        assertThat(codes.redeem(fresh)).contains(PLAYER);

        given(clock.instant()).willReturn(NOW.plus(LoginCodes.LIFETIME).plusSeconds(1));
        assertThat(codes.redeem(stale)).isEmpty();
    }
}
