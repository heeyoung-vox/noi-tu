package vn.io.vohuydang.noi_tu_backend.player;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;

class NicknamesTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Võ Huy Đặng          | Võ Huy Đặng",
            "'  Huy   Đặng  '     | Huy Đặng",
            "Huy 🎮 Đặng           | Huy Đặng",
            "Nguyễn Thị Minh Khai Phường | Nguyễn Thị Minh Khai",
            "<script>alert</script> | scriptalertscript",
            "A                    | Người chơi",
            "🎮🎮🎮                 | Người chơi",
    })
    void makesAValidNicknameFromAProviderName(String displayName, String nickname) {
        assertThat(Nicknames.fromDisplayName(displayName)).isEqualTo(nickname);
        assertThat(nickname).hasSizeBetween(Nicknames.MIN_LENGTH, Nicknames.MAX_LENGTH).matches(Nicknames.ALLOWED);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void fallsBackWhenTheProviderGivesNoName(String displayName) {
        assertThat(Nicknames.fromDisplayName(displayName)).isEqualTo(Nicknames.FALLBACK);
    }
}
