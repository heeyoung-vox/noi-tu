package vn.io.vohuydang.noi_tu_backend.daily;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import vn.io.vohuydang.noi_tu_backend.dictionary.Dictionary;
import vn.io.vohuydang.noi_tu_backend.dictionary.Word;

class DailyChallengeTest {

    private static final List<String> WORDS = List.of("hòa bình", "bình minh", "bình an", "an toàn", "toàn bộ",
            "bộ đội", "đội ngũ", "ngũ cốc", "cốc chén", "chén bát", "học sinh", "sinh viên", "viên chức");

    private static Dictionary dictionary(List<String> words) {
        return new Dictionary(words.stream().map(w -> Word.of(w.split(" "))).toList());
    }

    private static DailyChallenge at(String instant, Dictionary dictionary) {
        return new DailyChallenge(dictionary, Clock.fixed(Instant.parse(instant), ZoneOffset.UTC));
    }

    @Test
    void theSameDateGivesTheSameWordWhateverTheOrderOfTheWordList() {
        List<String> shuffled = new ArrayList<>(WORDS);
        Collections.shuffle(shuffled, new java.util.Random(7));
        DailyChallenge a = at("2026-12-04T05:00:00Z", dictionary(WORDS));
        DailyChallenge b = at("2026-12-04T05:00:00Z", dictionary(shuffled));

        for (int day = 0; day < 60; day++) {
            LocalDate date = LocalDate.of(2026, 12, 4).plusDays(day);
            assertThat(a.startWord(date)).isEqualTo(b.startWord(date));
        }
    }

    @Test
    void theStartWordIsAWordThatHasAnAnswer() {
        Dictionary dictionary = dictionary(WORDS);
        DailyChallenge challenge = at("2026-12-04T05:00:00Z", dictionary);

        IntStream.range(0, 200).mapToObj(day -> LocalDate.of(2026, 1, 1).plusDays(day)).forEach(date -> {
            Word word = challenge.startWord(date);
            assertThat(dictionary.wordsStartingWith(word.last())).anyMatch(next -> !next.equals(word));
        });
    }

    @Test
    void differentDaysSpreadOverTheCandidates() {
        DailyChallenge challenge = at("2026-12-04T05:00:00Z", dictionary(WORDS));

        long distinct = IntStream.range(0, 30).mapToObj(d -> challenge.startWord(LocalDate.of(2026, 12, 1).plusDays(d)))
                .distinct().count();

        assertThat(distinct).isGreaterThan(5);
    }

    @Test
    void todayIsTheDateInVietnamAtTheEdgesOfTheDay() {
        Dictionary dictionary = dictionary(WORDS);
        // Vietnam is UTC+7: 16:59 UTC is 23:59 on the 4th there, 17:01 UTC is 00:01 on the 5th.
        assertThat(at("2026-12-04T16:59:00Z", dictionary).today()).isEqualTo(LocalDate.of(2026, 12, 4));
        assertThat(at("2026-12-04T17:01:00Z", dictionary).today()).isEqualTo(LocalDate.of(2026, 12, 5));
        assertThat(at("2026-12-04T17:00:00Z", dictionary).today()).isEqualTo(LocalDate.of(2026, 12, 5));
        // At 02:00 Vietnam time UTC is still on the previous date.
        assertThat(at("2026-12-04T19:00:00Z", dictionary).today()).isEqualTo(LocalDate.of(2026, 12, 5));
        assertThat(at("2026-12-04T05:00:00Z", dictionary).today()).isEqualTo(LocalDate.of(2026, 12, 4));
    }

    @Test
    void theWordChangesAtVietnamMidnightNotUtcMidnight() {
        Dictionary dictionary = dictionary(WORDS);
        DailyChallenge before = at("2026-12-04T16:59:00Z", dictionary);
        DailyChallenge after = at("2026-12-04T17:01:00Z", dictionary);

        assertThat(before.startWord(before.today())).isEqualTo(before.startWord(LocalDate.of(2026, 12, 4)));
        assertThat(after.startWord(after.today())).isEqualTo(after.startWord(LocalDate.of(2026, 12, 5)));
    }

    @Test
    void aDictionaryWithNoOpeningCannotHostAChallenge() {
        assertThatThrownBy(() -> at("2026-12-04T05:00:00Z", dictionary(List.of("hòa bình"))))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
