package vn.io.vohuydang.noi_tu_backend.word;

/**
 * The answer to "is this a word, and can anything follow it?". Sent to the browser as JSON.
 * When {@code valid} is false, the other fields are null and 0.
 */
public record WordCheckResult(
        boolean valid,
        String word,
        String lastSyllable,
        int nextWordCount) {

    static WordCheckResult notFound() {
        return new WordCheckResult(false, null, null, 0);
    }
}
