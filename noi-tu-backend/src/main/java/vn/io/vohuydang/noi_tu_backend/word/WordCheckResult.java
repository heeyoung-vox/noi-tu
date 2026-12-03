package vn.io.vohuydang.noi_tu_backend.word;

import java.util.List;

/**
 * The answer to "is this a word, and what can follow it?". Sent to the browser as JSON.
 * When {@code valid} is false, the other fields are null, 0 and empty.
 */
public record WordCheckResult(
        boolean valid,
        String word,
        String lastSyllable,
        int nextWordCount,
        List<String> nextWordExamples) {

    static WordCheckResult notFound() {
        return new WordCheckResult(false, null, null, 0, List.of());
    }
}
