package vn.io.vohuydang.noi_tu_backend.dictionary;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** All playable words, indexed for the three questions the game asks. Immutable and thread-safe. */
public final class Dictionary {

    private static final String TONE_MARKS = "̣̀́̉̃"; // huyền, sắc, hỏi, ngã, nặng
    // \p{Z} also covers the no-break space some phone keyboards insert.
    private static final Pattern SPACES = Pattern.compile("[\\s\\p{Z}]+");

    private final List<Word> words;
    private final Map<String, Word> wordsByKey;
    private final Map<String, List<Word>> wordsByFirst;
    private final int deadEndCount;

    public Dictionary(Collection<Word> words) {
        Map<String, Word> byKey = new HashMap<>();
        Map<String, List<Word>> byFirst = new LinkedHashMap<>();
        for (Word word : words) {
            if (byKey.putIfAbsent(key(word.syllables()), word) == null) {
                byFirst.computeIfAbsent(word.first(), k -> new ArrayList<>()).add(word);
            }
        }
        this.words = List.copyOf(byKey.values());
        this.wordsByKey = Map.copyOf(byKey);
        this.wordsByFirst = byFirst.entrySet().stream()
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, e -> List.copyOf(e.getValue())));
        this.deadEndCount = (int) wordsByKey.values().stream().map(Word::last).distinct().filter(this::isDeadEnd).count();
    }

    /**
     * Looks up what a player typed. Ignores case, extra spaces, Unicode form and where the tone mark
     * sits, so "  Hoà   Bình " finds "hòa bình". Empty if it is not a word in the list.
     */
    public Optional<Word> find(String text) {
        String cleaned = Normalizer.normalize(text, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        List<String> syllables = SPACES.splitAsStream(cleaned).filter(s -> !s.isEmpty()).toList();
        return Optional.ofNullable(wordsByKey.get(key(syllables)));
    }

    /** Every word, once each. */
    public List<Word> words() {
        return words;
    }

    /** Words the next player may answer with after a word ending in this syllable. */
    public List<Word> wordsStartingWith(String syllable) {
        return wordsByFirst.getOrDefault(syllable, List.of());
    }

    /** True if no word starts with this syllable, so a word ending in it wins the game. */
    public boolean isDeadEnd(String syllable) {
        return !wordsByFirst.containsKey(syllable);
    }

    public int size() {
        return wordsByKey.size();
    }

    public int firstSyllableCount() {
        return wordsByFirst.size();
    }

    /** How many distinct last syllables are dead ends. */
    public int deadEndCount() {
        return deadEndCount;
    }

    private static String key(List<String> syllables) {
        return syllables.stream().map(Dictionary::key).collect(Collectors.joining(" "));
    }

    /**
     * The syllable's letters without the tone mark, followed by the tone mark. "hoà" and "hòa" get the
     * same key: a syllable has one tone, and where it is written is only a spelling convention.
     */
    private static String key(String syllable) {
        StringBuilder letters = new StringBuilder();
        StringBuilder tones = new StringBuilder();
        for (char c : Normalizer.normalize(syllable, Normalizer.Form.NFD).toCharArray()) {
            (TONE_MARKS.indexOf(c) >= 0 ? tones : letters).append(c);
        }
        return Normalizer.normalize(letters, Normalizer.Form.NFC) + tones;
    }
}
