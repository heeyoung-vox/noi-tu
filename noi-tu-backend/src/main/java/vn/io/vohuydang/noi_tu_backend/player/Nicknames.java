package vn.io.vohuydang.noi_tu_backend.player;

import java.text.Normalizer;

/** The nickname rules shared by guests (typed by the player) and provider sign-ins (taken from the account's name). */
final class Nicknames {

    static final int MIN_LENGTH = 2;
    static final int MAX_LENGTH = 20;
    static final String ALLOWED = "[\\p{L}\\p{M}\\p{N} ._-]+";
    static final String FALLBACK = "Người chơi";

    private Nicknames() {
    }

    /** NFC, single spaces, trimmed. */
    static String tidy(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFC).strip().replaceAll("\\s+", " ");
    }

    /** A valid nickname from a provider's display name: disallowed characters dropped, cut to 20, or a fallback. */
    static String fromDisplayName(String name) {
        if (name == null) {
            return FALLBACK;
        }
        String kept = tidy(tidy(name).replaceAll("[^\\p{L}\\p{M}\\p{N} ._-]", ""));
        if (kept.length() > MAX_LENGTH) {
            kept = kept.substring(0, MAX_LENGTH).strip();
        }
        return kept.length() >= MIN_LENGTH ? kept : FALLBACK;
    }
}
