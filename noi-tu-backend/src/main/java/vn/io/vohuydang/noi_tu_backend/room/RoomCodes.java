package vn.io.vohuydang.noi_tu_backend.room;

import java.util.function.Predicate;
import java.util.random.RandomGenerator;

/**
 * Makes the short codes friends type to join a room. The alphabet leaves out characters that look alike when read
 * aloud or from a screen (0/O, 1/I/L), so a code can be shared by voice. Randomness comes from a
 * {@code SecureRandom} in production so codes can't be guessed in order; tests pass a seeded generator.
 */
public final class RoomCodes {

    static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    static final int LENGTH = 5;

    private final RandomGenerator random;

    public RoomCodes(RandomGenerator random) {
        this.random = random;
    }

    /** A new code that {@code inUse} doesn't know. Tries again on a clash (rare: 31^5 is about 28 million codes). */
    public String generate(Predicate<String> inUse) {
        while (true) {
            StringBuilder code = new StringBuilder(LENGTH);
            for (int i = 0; i < LENGTH; i++) {
                code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
            }
            if (!inUse.test(code.toString())) {
                return code.toString();
            }
        }
    }
}
