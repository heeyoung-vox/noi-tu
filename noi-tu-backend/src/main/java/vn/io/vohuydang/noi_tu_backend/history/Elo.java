package vn.io.vohuydang.noi_tu_backend.history;

/**
 * The Elo rating formula, as plain maths. Each player has an expected score against the other (from 0 to 1, from the
 * rating gap); after the game the rating moves by {@code K * (actual - expected)}, so beating a stronger player pays
 * more than beating a weaker one, and what one gains the other loses (apart from rounding and the floor).
 */
public final class Elo {

    public static final int K = 32;
    /** Nobody drops below this, so a bad streak can't make a rating meaningless. */
    public static final int FLOOR = 100;

    private Elo() {
    }

    /** The chance (0..1) that a player rated {@code rating} beats one rated {@code opponent}. */
    public static double expected(int rating, int opponent) {
        return 1.0 / (1.0 + Math.pow(10, (opponent - rating) / 400.0));
    }

    /** The new rating after a win ({@code won}) or a loss. */
    public static int update(int rating, int opponent, boolean won) {
        double change = K * ((won ? 1.0 : 0.0) - expected(rating, opponent));
        return Math.max(FLOOR, (int) Math.round(rating + change));
    }
}
