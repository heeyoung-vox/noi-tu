package vn.io.vohuydang.noi_tu_backend.history;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Everything the history needs about one finished game, handed over by the code that ran it. Plain data, so the
 * game's lock is released before anything touches the database.
 *
 * @param id         chosen when the game began; the same id twice means the same game, so it is stored once
 * @param humans     player ids (the names {@code Game} uses) of every person who played, including people who left
 *                   mid-game. The bot is not listed.
 * @param winner     the winning person's id; null if the bot won
 * @param dailyDate  the Vietnam date of a daily challenge; null for every other mode
 */
public record GameResult(String id, GameMode mode, Instant startedAt, Instant endedAt, int words, List<String> humans,
        String winner, LocalDate dailyDate) {

    public GameResult {
        humans = List.copyOf(humans);
    }

    public boolean won(String player) {
        return player.equals(winner);
    }
}
