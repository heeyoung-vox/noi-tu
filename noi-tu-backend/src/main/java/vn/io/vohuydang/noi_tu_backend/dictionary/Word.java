package vn.io.vohuydang.noi_tu_backend.dictionary;

import java.util.List;

/** A word of two or more syllables as spelled in words.txt. Get one from {@link Dictionary#find(String)}. */
public record Word(List<String> syllables) {

    public Word {
        if (syllables.size() < 2) {
            throw new IllegalArgumentException("A word needs at least two syllables: " + syllables);
        }
        syllables = List.copyOf(syllables);
    }

    public static Word of(String... syllables) {
        return new Word(List.of(syllables));
    }

    public String first() {
        return syllables.getFirst();
    }

    public String last() {
        return syllables.getLast();
    }

    @Override
    public String toString() {
        return String.join(" ", syllables);
    }
}
