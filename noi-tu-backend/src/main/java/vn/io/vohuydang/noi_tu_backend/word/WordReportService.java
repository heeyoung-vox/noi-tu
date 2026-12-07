package vn.io.vohuydang.noi_tu_backend.word;

import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import vn.io.vohuydang.noi_tu_backend.daily.DailyChallenge;

/**
 * "This word is missing". Reporting is cheap for the player and bounded for us: the same word from the same player is
 * stored once (and answered the same way, so a retry is harmless), and a player can send {@link #DAILY_LIMIT} new
 * reports per Vietnam day.
 */
@Service
public class WordReportService {

    static final int MAX_TEXT = 60;
    static final int MAX_NOTE = 200;
    static final int DAILY_LIMIT = 20;
    private static final Pattern SPACES = Pattern.compile("[\\s\\p{Z}]+");

    private final WordReportRepository reports;
    private final Clock clock;

    WordReportService(WordReportRepository reports, Clock clock) {
        this.reports = reports;
        this.clock = clock;
    }

    void report(UUID player, String text, String note) {
        String normalized = normalize(text);
        if (normalized.isEmpty() || normalized.length() > MAX_TEXT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "text must be 1 to " + MAX_TEXT + " characters");
        }
        String cleanNote = note == null || note.isBlank() ? null : note.strip();
        if (cleanNote != null && cleanNote.length() > MAX_NOTE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "note must be at most " + MAX_NOTE + " characters");
        }
        if (reports.existsByPlayerIdAndText(player, normalized)) {
            return;
        }
        LocalDate today = DailyChallenge.dateOf(clock.instant());
        if (reports.countByPlayerIdAndCreatedAtGreaterThanEqual(player,
                today.atStartOfDay(DailyChallenge.ZONE).toInstant()) >= DAILY_LIMIT) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "At most " + DAILY_LIMIT + " reports a day, please try again tomorrow");
        }
        try {
            reports.save(new WordReport(player, normalized, cleanNote, clock.instant()));
        } catch (DataIntegrityViolationException duplicate) {
            // Two identical requests raced; the unique index let one in. The other is a harmless repeat.
        }
    }

    /** Same cleaning as the word check: NFC, lower case, single spaces, no spaces at the ends. */
    static String normalize(String text) {
        if (text == null) {
            return "";
        }
        String nfc = Normalizer.normalize(text, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        return SPACES.matcher(nfc).replaceAll(" ").strip();
    }
}
