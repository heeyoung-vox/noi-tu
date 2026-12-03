package vn.io.vohuydang.noi_tu_backend.word;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import vn.io.vohuydang.noi_tu_backend.dictionary.Dictionary;
import vn.io.vohuydang.noi_tu_backend.dictionary.Word;

class WordServiceTest {

    private final WordService service = new WordService(new Dictionary(Stream.of(
            "hòa bình", "bình an", "bình minh", "bình thường", "bình yên", "bình tĩnh", "bình dân", "minh mẫn")
            .map(w -> Word.of(w.split(" "))).toList()));

    @Test
    void describesAValidWordAndWhatCanFollowIt() {
        WordCheckResult result = service.check("Hoà Bình");

        assertThat(result.valid()).isTrue();
        assertThat(result.word()).isEqualTo("hòa bình");
        assertThat(result.lastSyllable()).isEqualTo("bình");
        assertThat(result.nextWordCount()).isEqualTo(6);
        assertThat(result.nextWordExamples())
                .hasSize(WordService.EXAMPLE_LIMIT)
                .containsExactly("bình an", "bình minh", "bình thường", "bình yên", "bình tĩnh");
    }

    @Test
    void aWordWithNoFollowerIsADeadEnd() {
        WordCheckResult result = service.check("minh mẫn");

        assertThat(result.valid()).isTrue();
        assertThat(result.nextWordCount()).isZero();
        assertThat(result.nextWordExamples()).isEmpty();
    }

    @Test
    void anUnknownWordIsNotValid() {
        assertThat(service.check("bình hòa")).isEqualTo(WordCheckResult.notFound());
    }
}
