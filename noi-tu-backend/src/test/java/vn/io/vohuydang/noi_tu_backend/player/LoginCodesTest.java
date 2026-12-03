package vn.io.vohuydang.noi_tu_backend.player;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.time.Clock;
import java.time.Instant;

import org.junit.jupiter.api.Test;

class LoginCodesTest {

    private static final Instant NOW = Instant.parse("2026-12-03T10:00:00Z");
    private static final VerifiedLogin GOOGLE_ACCOUNT = new VerifiedLogin("google", "1098765", "Huy");

    private final Clock clock = mock(Clock.class);
    private final LoginCodes codes = new LoginCodes(clock);

    @Test
    void aCodeIsRedeemedOnceForTheAccountItWasIssuedFor() {
        given(clock.instant()).willReturn(NOW);
        String code = codes.issue(GOOGLE_ACCOUNT);

        assertThat(code).hasSize(43);
        assertThat(codes.redeem(code)).contains(GOOGLE_ACCOUNT);
        assertThat(codes.redeem(code)).isEmpty();
    }

    @Test
    void aCodeExpiresAfterSixtySeconds() {
        given(clock.instant()).willReturn(NOW);
        String fresh = codes.issue(GOOGLE_ACCOUNT);
        String stale = codes.issue(GOOGLE_ACCOUNT);

        given(clock.instant()).willReturn(NOW.plus(LoginCodes.LIFETIME));
        assertThat(codes.redeem(fresh)).contains(GOOGLE_ACCOUNT);

        given(clock.instant()).willReturn(NOW.plus(LoginCodes.LIFETIME).plusSeconds(1));
        assertThat(codes.redeem(stale)).isEmpty();
    }
}
