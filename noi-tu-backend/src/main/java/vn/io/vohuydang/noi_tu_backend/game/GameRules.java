package vn.io.vohuydang.noi_tu_backend.game;

import java.time.Duration;

/**
 * Timing rules. {@code grace} absorbs network lag: a word sent just before the deadline may arrive a little after it,
 * so the server still accepts it for this long. The player only ever sees {@code turnTime}.
 */
public record GameRules(Duration turnTime, Duration grace) {

    public static final GameRules STANDARD = new GameRules(Duration.ofSeconds(15), Duration.ofMillis(300));
}
