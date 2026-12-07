package vn.io.vohuydang.noi_tu_backend.history;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class EloTest {

    @Test
    void equalPlayersAreExpectedToScoreHalf() {
        assertThat(Elo.expected(1000, 1000)).isEqualTo(0.5);
    }

    @Test
    void aHundredAndNinetyFivePointsUpIsExpectedToWinAboutThreeTimesInFour() {
        assertThat(Elo.expected(1200, 1000)).isCloseTo(0.7597, within(0.0001));
        assertThat(Elo.expected(1000, 1200)).isCloseTo(0.2403, within(0.0001));
    }

    @Test
    void equalPlayersMoveSixteenPoints() {
        assertThat(Elo.update(1000, 1000, true)).isEqualTo(1016);
        assertThat(Elo.update(1000, 1000, false)).isEqualTo(984);
    }

    @Test
    void beatingAStrongerPlayerPaysMoreThanBeatingAWeakerOne() {
        assertThat(Elo.update(1000, 1200, true)).isEqualTo(1024); // 1000 + 32 * 0.7597 = 1024.3
        assertThat(Elo.update(1200, 1000, true)).isEqualTo(1208); // 1200 + 32 * 0.2403 = 1207.7
        assertThat(Elo.update(1200, 1000, false)).isEqualTo(1176); // 1200 - 32 * 0.7597 = 1175.7
    }

    @Test
    void neverDropsBelowTheFloor() {
        assertThat(Elo.update(100, 1000, false)).isEqualTo(100);
        assertThat(Elo.update(105, 105, false)).isEqualTo(100);
    }
}
