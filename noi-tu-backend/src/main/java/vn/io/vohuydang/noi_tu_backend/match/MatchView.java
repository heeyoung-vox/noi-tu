package vn.io.vohuydang.noi_tu_backend.match;

/**
 * Where the player is in quick match, sent on {@code /user/queue/match}. SEARCHING: waiting for an opponent;
 * MATCHED_ROOM: paired with a person, the room's views follow on {@code /user/queue/room}; MATCHED_BOT: nobody came,
 * a solo game against the easy bot began (views on {@code /user/queue/solo}); IDLE: not queued (also after cancel).
 */
public record MatchView(String status) {

    static final MatchView SEARCHING = new MatchView("SEARCHING");
    static final MatchView MATCHED_ROOM = new MatchView("MATCHED_ROOM");
    static final MatchView MATCHED_BOT = new MatchView("MATCHED_BOT");
    static final MatchView IDLE = new MatchView("IDLE");
}
