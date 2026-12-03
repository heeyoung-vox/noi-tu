package vn.io.vohuydang.noi_tu_backend.game;

import java.time.Instant;

import vn.io.vohuydang.noi_tu_backend.dictionary.Word;

/** Everything that can happen when a player sends a word. Only {@link Accepted} changes the game. */
public sealed interface PlayResult {

    /** The word is on the chain. It's now {@code nextPlayer}'s turn, until {@code deadline}. */
    record Accepted(Word word, String nextPlayer, Instant deadline) implements PlayResult {
    }

    /** The word doesn't count. It is still the same player's turn, and their clock keeps running. */
    record Rejected(Reason reason) implements PlayResult {
    }

    record NotYourTurn() implements PlayResult {
    }

    /** Arrived after the deadline plus grace. The timer will end this player's turn. */
    record TooLate() implements PlayResult {
    }

    record GameOver() implements PlayResult {
    }

    enum Reason {
        NOT_IN_DICTIONARY,
        /** Doesn't start with the last syllable of the previous word. */
        WRONG_START,
        ALREADY_PLAYED
    }
}
