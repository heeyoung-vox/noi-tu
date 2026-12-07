package vn.io.vohuydang.noi_tu_backend.daily;

/** One leaderboard line as the database returns it, before ranks are added. */
public record DailyRow(String nickname, int length) {
}
