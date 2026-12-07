package vn.io.vohuydang.noi_tu_backend.daily;

import java.util.List;

/**
 * Response of GET /api/daily.
 *
 * @param date       the Vietnam date, e.g. "2026-12-04"
 * @param bestLength the caller's best chain today; null if they haven't played it
 */
public record DailyView(String date, String startWord, Integer bestLength, List<Entry> leaderboard) {

    public record Entry(int rank, String nickname, int length) {
    }
}
