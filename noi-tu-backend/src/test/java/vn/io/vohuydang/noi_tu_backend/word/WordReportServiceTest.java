package vn.io.vohuydang.noi_tu_backend.word;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class WordReportServiceTest {

    // 00:30 on 2026-12-05 in Vietnam: the day started at 2026-12-04T17:00:00Z
    private static final Instant NOW = Instant.parse("2026-12-04T17:30:00Z");

    private final WordReportRepository reports = mock(WordReportRepository.class);
    private final WordReportService service = new WordReportService(reports, Clock.fixed(NOW, ZoneOffset.UTC));
    private final UUID player = UUID.randomUUID();

    private static void assertStatus(Throwable e, HttpStatus status) {
        assertThat(e).isInstanceOfSatisfying(ResponseStatusException.class,
                r -> assertThat(r.getStatusCode()).isEqualTo(status));
    }

    @Test
    void storesTheNormalisedTextAndTrimmedNote() {
        service.report(player, "  Hòa   BÌNH	", "  nghĩa là peace ");

        ArgumentCaptor<WordReport> saved = ArgumentCaptor.forClass(WordReport.class);
        verify(reports).save(saved.capture());
        assertThat(saved.getValue().getText()).isEqualTo("hòa bình");
        assertThat(saved.getValue().getNote()).isEqualTo("nghĩa là peace");
        assertThat(saved.getValue().getPlayerId()).isEqualTo(player);
    }

    @Test
    void aBlankNoteIsStoredAsNull() {
        service.report(player, "xin chào", "   ");

        ArgumentCaptor<WordReport> saved = ArgumentCaptor.forClass(WordReport.class);
        verify(reports).save(saved.capture());
        assertThat(saved.getValue().getNote()).isNull();
    }

    @Test
    void theSameWordFromTheSamePlayerIsIgnoredSilentlyAndDoesNotCountAgainstTheLimit() {
        given(reports.existsByPlayerIdAndText(player, "hòa bình")).willReturn(true);

        assertThatCode(() -> service.report(player, "Hòa  Bình", null)).doesNotThrowAnyException();

        verify(reports, never()).save(any());
        verify(reports, never()).countByPlayerIdAndCreatedAtGreaterThanEqual(any(), any());
    }

    @Test
    void aRacingDuplicateRejectedByTheUniqueIndexIsAlsoSilent() {
        given(reports.save(any())).willThrow(new DataIntegrityViolationException("duplicate"));

        assertThatCode(() -> service.report(player, "hòa bình", null)).doesNotThrowAnyException();
    }

    @Test
    void textMustBeOneToSixtyCharactersAfterTrimming() {
        assertThatThrownBy(() -> service.report(player, "    ", null)).satisfies(e -> assertStatus(e, HttpStatus.BAD_REQUEST));
        assertThatThrownBy(() -> service.report(player, null, null)).satisfies(e -> assertStatus(e, HttpStatus.BAD_REQUEST));
        assertThatThrownBy(() -> service.report(player, "a".repeat(61), null))
                .satisfies(e -> assertStatus(e, HttpStatus.BAD_REQUEST));
        assertThatCode(() -> service.report(player, "  " + "a".repeat(60) + "  ", null)).doesNotThrowAnyException();
    }

    @Test
    void aNoteLongerThanTwoHundredCharactersIsRefused() {
        assertThatThrownBy(() -> service.report(player, "hòa bình", "n".repeat(201)))
                .satisfies(e -> assertStatus(e, HttpStatus.BAD_REQUEST));
        assertThatCode(() -> service.report(player, "hòa bình", "n".repeat(200))).doesNotThrowAnyException();
    }

    @Test
    void theTwentyFirstReportOfAVietnamDayIs429() {
        given(reports.countByPlayerIdAndCreatedAtGreaterThanEqual(player, Instant.parse("2026-12-04T17:00:00Z")))
                .willReturn(20L);

        assertThatThrownBy(() -> service.report(player, "từ mới", null))
                .satisfies(e -> assertStatus(e, HttpStatus.TOO_MANY_REQUESTS));
        verify(reports, never()).save(any());
    }

    @Test
    void theNineteenthAndTwentiethAreStillAccepted() {
        given(reports.countByPlayerIdAndCreatedAtGreaterThanEqual(player, Instant.parse("2026-12-04T17:00:00Z")))
                .willReturn(19L);

        assertThatCode(() -> service.report(player, "từ mới", null)).doesNotThrowAnyException();
        verify(reports).save(any());
        verify(reports, never()).countByPlayerIdAndCreatedAtGreaterThanEqual(any(), org.mockito.ArgumentMatchers.eq(Instant.EPOCH));
    }
}
