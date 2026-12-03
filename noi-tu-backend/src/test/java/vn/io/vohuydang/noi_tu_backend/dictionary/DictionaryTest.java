package vn.io.vohuydang.noi_tu_backend.dictionary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.text.Normalizer;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;

class DictionaryTest {

    private static Dictionary dictionaryOf(String... words) {
        return new Dictionary(Stream.of(words).map(w -> Word.of(w.split(" "))).toList());
    }

    private final Dictionary dictionary = dictionaryOf(
            "hòa bình", "bình yên", "bình minh", "hòa giải", "hòa bình",
            "thủy thủ", "khóa học", "tọa đàm", "lũy tre", "quý giá", "gìn giữ",
            "ngoài trời", "khuỷu tay", "người ta", "nhà trai",
            "hòa bình thế giới", "bình chân như vại");

    @ParameterizedTest(name = "\"{0}\" finds \"{1}\"")
    @CsvSource({
            "hòa bình,          hòa bình",
            "hoà bình,          hòa bình",
            "thuỷ thủ,          thủy thủ",
            "khoá học,          khóa học",
            "toạ đàm,           tọa đàm",
            "luỹ tre,           lũy tre",
            "qúy giá,           quý giá",
            "gìn giữ,           gìn giữ",
            "ngoài trời,        ngoài trời",
            "khuỷu tay,         khuỷu tay",
            "người ta,          người ta",
            "Hòa Bình,          hòa bình",
            "HOÀ BÌNH,          hòa bình",
            "'  nhà   trai ',    nhà trai",
            "'nhà trai',    nhà trai",
            "Hoà bình thế giới, hòa bình thế giới",
            "bình chân như vại, bình chân như vại",
    })
    void findsWordsHoweverThePlayerTypesThem(String typed, String expected) {
        assertThat(dictionary.find(typed)).hasValueSatisfying(w -> assertThat(w.toString()).isEqualTo(expected));
    }

    @Test
    void findsDecomposedUnicode() {
        String decomposed = Normalizer.normalize("hòa bình", Normalizer.Form.NFD);
        assertThat(decomposed).isNotEqualTo("hòa bình");
        assertThat(dictionary.find(decomposed)).contains(Word.of("hòa", "bình"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "", "   ", "hòa", "hòa bình yên", "hòa bình thế", "hòa-bình", "hòa 1",
            "bình hòa", "hóa bình", "hoa bình", "hòà bình",
    })
    void findsNothingForTextThatIsNotAWordInTheList(String typed) {
        assertThat(dictionary.find(typed)).isEmpty();
    }

    @Test
    void chainsOnFirstAndLastSyllableWhateverTheLength() {
        Word longWord = dictionary.find("hòa bình thế giới").orElseThrow();
        assertThat(longWord.first()).isEqualTo("hòa");
        assertThat(longWord.last()).isEqualTo("giới");
        assertThat(dictionary.wordsStartingWith("bình"))
                .containsExactly(Word.of("bình", "yên"), Word.of("bình", "minh"), Word.of("bình", "chân", "như", "vại"));
    }

    @Test
    void listsTheWordsThatCanFollowASyllable() {
        assertThat(dictionary.wordsStartingWith("yên")).isEmpty();
        assertThat(dictionary.wordsStartingWith("bình")).isUnmodifiable();
    }

    @Test
    void findsDeadEnds() {
        assertThat(dictionary.isDeadEnd("yên")).isTrue();
        assertThat(dictionary.isDeadEnd("giới")).isTrue();
        assertThat(dictionary.isDeadEnd("bình")).isFalse();
    }

    @Test
    void countsEachWordOnce() {
        Dictionary small = dictionaryOf("hòa bình", "bình yên", "hòa bình", "hoà bình", "bình chân như vại");
        assertThat(small.size()).isEqualTo(3);
        assertThat(small.firstSyllableCount()).isEqualTo(2);
        assertThat(small.deadEndCount()).isEqualTo(2); // yên, vại
    }

    @Test
    void aWordNeedsTwoSyllables() {
        assertThatThrownBy(() -> new Word(List.of("hòa"))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void realWordListMatchesThePythonScript() throws IOException {
        Dictionary real = DictionaryConfig.load(new ClassPathResource(DictionaryConfig.WORDS_FILE));

        assertThat(real.size()).isEqualTo(44_588);
        assertThat(real.firstSyllableCount()).isEqualTo(5_298);
        assertThat(real.deadEndCount()).isEqualTo(1_455);
        assertThat(real.find("hoà bình")).contains(Word.of("hòa", "bình"));
        assertThat(real.find("hòa bình thế giới")).as("the game list is two-syllable words only").isEmpty();
    }
}
