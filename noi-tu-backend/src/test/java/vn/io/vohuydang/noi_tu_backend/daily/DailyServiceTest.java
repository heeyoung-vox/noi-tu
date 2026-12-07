package vn.io.vohuydang.noi_tu_backend.daily;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import vn.io.vohuydang.noi_tu_backend.dictionary.Dictionary;
import vn.io.vohuydang.noi_tu_backend.dictionary.Word;

class DailyServiceTest {

    private final Dictionary dictionary = new Dictionary(Stream.of("hòa bình", "bình minh", "bình an", "an toàn")
            .map(w -> Word.of(w.split(" "))).toList());
    // 23:59 in Vietnam on 2026-12-04
    private final DailyChallenge challenge = new DailyChallenge(dictionary,
            Clock.fixed(Instant.parse("2026-12-04T16:59:00Z"), ZoneOffset.UTC));
    private final DailyScores scores = mock(DailyScores.class);
    private final DailyService service = new DailyService(challenge, scores);
    private final UUID player = UUID.randomUUID();

    @Test
    void showsTodaysWordTheCallersBestAndRankedLeaderboard() {
        LocalDate date = LocalDate.of(2026, 12, 4);
        given(scores.top(date)).willReturn(List.of(new DailyRow("Lan", 12), new DailyRow("Huy", 9)));
        given(scores.bestOf(date, player)).willReturn(Optional.of(9));

        DailyView view = service.today(player);

        assertThat(view.date()).isEqualTo("2026-12-04");
        assertThat(view.startWord()).isEqualTo(challenge.startWord(date).toString());
        assertThat(view.bestLength()).isEqualTo(9);
        assertThat(view.leaderboard()).containsExactly(new DailyView.Entry(1, "Lan", 12), new DailyView.Entry(2, "Huy", 9));
    }

    @Test
    void bestLengthIsNullWhenTheCallerHasNotPlayed() {
        given(scores.top(LocalDate.of(2026, 12, 4))).willReturn(List.of());
        given(scores.bestOf(LocalDate.of(2026, 12, 4), player)).willReturn(Optional.empty());

        assertThat(service.today(player).bestLength()).isNull();
    }
}
