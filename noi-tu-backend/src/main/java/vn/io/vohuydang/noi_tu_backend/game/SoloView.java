package vn.io.vohuydang.noi_tu_backend.game;

import java.time.Instant;
import java.util.List;

/**
 * Everything the page needs to draw a solo game, sent after every change. The page just shows the latest one,
 * so a missed message or a reconnect can't leave it out of step.
 *
 * @param turn       whose turn it is; null once the game is over
 * @param deadline   when the current turn ends
 * @param serverTime the server's clock when this was sent: the page counts down {@code deadline - serverTime},
 *                   so a phone whose clock is wrong still shows the right time left
 * @param outcome    null while playing
 * @param rejection  why the player's last word didn't count; null otherwise
 * @param daily      true in a daily challenge (the chain opened with the day's word)
 */
public record SoloView(List<String> chain, Turn turn, Instant deadline, Instant serverTime, Outcome outcome,
        Rejection rejection, boolean daily) {

    /** A normal (non-daily) view; keeps the original six-argument form working. */
    public SoloView(List<String> chain, Turn turn, Instant deadline, Instant serverTime, Outcome outcome,
            Rejection rejection) {
        this(chain, turn, deadline, serverTime, outcome, rejection, false);
    }

    public enum Turn { YOU, BOT }

    public enum Outcome { WON, LOST }

    public record Rejection(String text, Reason reason) {
    }

    public enum Reason { NOT_IN_DICTIONARY, WRONG_START, ALREADY_PLAYED, NOT_YOUR_TURN, TOO_LATE, GAME_OVER }
}
