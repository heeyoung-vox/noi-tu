package vn.io.vohuydang.noi_tu_backend.room;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

class RoomCodesTest {

    private final RoomCodes codes = new RoomCodes(new Random(1));

    @Test
    void aCodeIsFiveCharactersWithoutConfusingOnes() {
        for (int i = 0; i < 500; i++) {
            assertThat(codes.generate(code -> false)).hasSize(5).matches("[A-Z2-9]{5}").doesNotContainPattern("[OIL01]");
        }
    }

    @Test
    void aCodeAlreadyInUseIsNeverReturned() {
        Set<String> taken = new HashSet<>();
        for (int i = 0; i < 300; i++) {
            String code = codes.generate(taken::contains);
            assertThat(taken.add(code)).isTrue();
        }
    }

    @Test
    void triesAgainWhenTheFirstCodeClashes() {
        int[] calls = {0};
        String code = codes.generate(c -> ++calls[0] < 3);
        assertThat(calls[0]).isEqualTo(3);
        assertThat(code).hasSize(5);
    }
}
