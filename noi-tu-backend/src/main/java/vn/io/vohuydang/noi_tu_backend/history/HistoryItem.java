package vn.io.vohuydang.noi_tu_backend.history;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * One line of GET /api/me/history.
 *
 * @param opponents    nicknames of the other people in the game; empty for games against the bot
 * @param ratingChange null unless it was a rated quick match
 */
public record HistoryItem(UUID id, GameMode mode, Instant endedAt, String result, int words, List<String> opponents,
        Integer ratingChange) {
}
