package vn.io.vohuydang.noi_tu_backend.daily;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;

import vn.io.vohuydang.noi_tu_backend.dictionary.Dictionary;
import vn.io.vohuydang.noi_tu_backend.dictionary.Word;
import vn.io.vohuydang.noi_tu_backend.game.EasyBot;

/**
 * Which date it is and which word that date opens with. Plain Java so tests can check both without Spring.
 *
 * <p>"Today" is the date in Vietnam, not UTC: players expect a new challenge at their midnight. The start word depends
 * only on the date and the dictionary: the candidates (the same words the bot may open with) are sorted once in a
 * fixed order, and the date picks one by {@code epochDay * a big prime mod size}. Nothing is stored and nothing is
 * random, so every server and every restart gives everyone the same word. (If the word list itself changes, so does
 * the mapping; that is the one thing that would move a day's word.)
 */
public final class DailyChallenge {

    public static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    /** Spreads consecutive days over the list instead of walking through it in order. */
    private static final long PRIME = 1_000_000_007L;

    private final List<Word> candidates;
    private final Clock clock;

    public DailyChallenge(Dictionary dictionary, Clock clock) {
        this.candidates = EasyBot.openingWords(dictionary).stream()
                .sorted(Comparator.comparing(Word::toString)).toList();
        this.clock = clock;
        if (candidates.isEmpty()) {
            throw new IllegalArgumentException("The dictionary has no word to open a daily challenge with");
        }
    }

    /** The current date in Vietnam. */
    public LocalDate today() {
        return dateOf(clock.instant());
    }

    public static LocalDate dateOf(Instant instant) {
        return LocalDate.ofInstant(instant, ZONE);
    }

    public Word startWord(LocalDate date) {
        return candidates.get((int) Math.floorMod(date.toEpochDay() * PRIME, (long) candidates.size()));
    }
}
