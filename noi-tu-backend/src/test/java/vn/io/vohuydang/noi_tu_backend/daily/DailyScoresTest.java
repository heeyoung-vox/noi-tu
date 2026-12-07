package vn.io.vohuydang.noi_tu_backend.daily;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class DailyScoresTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 4);
    private static final Instant T1 = Instant.parse("2026-12-04T10:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-04T11:00:00Z");

    private final DailyScoreRepository repository = mock(DailyScoreRepository.class);
    private final DailyScores scores = new DailyScores(repository);
    private final UUID player = UUID.randomUUID();

    @Test
    void theFirstGameOfTheDayCreatesTheScore() {
        given(repository.findById(new DailyScore.Key(DATE, player))).willReturn(Optional.empty());

        scores.recordBest(DATE, player, 6, T1);

        ArgumentCaptor<DailyScore> saved = ArgumentCaptor.forClass(DailyScore.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getBestLength()).isEqualTo(6);
    }

    @Test
    void aLongerChainReplacesTheBest() {
        DailyScore existing = new DailyScore(DATE, player, 6, T1);
        given(repository.findById(existing.getId())).willReturn(Optional.of(existing));

        scores.recordBest(DATE, player, 9, T2);

        assertThat(existing.getBestLength()).isEqualTo(9);
    }

    @Test
    void aShorterOrEqualChainKeepsTheBestAndWhenItWasReached() {
        DailyScore existing = new DailyScore(DATE, player, 6, T1);
        given(repository.findById(existing.getId())).willReturn(Optional.of(existing));

        scores.recordBest(DATE, player, 4, T2);
        scores.recordBest(DATE, player, 6, T2);

        assertThat(existing.getBestLength()).isEqualTo(6);
        verify(repository, never()).save(any());
    }
}
