package vn.io.vohuydang.noi_tu_backend.room;

import java.time.Instant;
import java.util.List;

import vn.io.vohuydang.noi_tu_backend.game.SoloView.Rejection;

/**
 * Everything the page needs to draw a room, sent to every member after each change on {@code /user/queue/room}.
 * The page just shows the latest one, like {@link vn.io.vohuydang.noi_tu_backend.game.SoloView}.
 *
 * <p>Two special shapes share this record so the page has one message type to handle: {@code code == null} with
 * {@code status == null} means "you are not in any room" (after leaving, or asking for the state of nothing), and
 * {@code code == null} with {@code error} set means the request you just sent failed.
 *
 * @param players   join order in the lobby, turn order once playing; a player who left mid-game stays listed as out
 * @param deadline  when the current turn ends (null unless playing)
 * @param serverTime the server's clock when this was sent, so the page can count down without trusting its own clock
 * @param rejection why this player's last word didn't count; only in the view sent to the player who sent it
 * @param error     a failed request: ROOM_NOT_FOUND, ROOM_FULL, ROOM_STARTED, NOT_HOST, NEED_MORE_PLAYERS,
 *                  NOT_IN_ROOM, NOT_PLAYING; only sent to the player who asked
 * @param seq       counts this room's changes (0 in "no room" and error views). Views can arrive late or out of
 *                  order after a reconnect, so the page drops any view whose seq is lower than the one it shows
 */
public record RoomView(String code, Status status, String hostId, List<Member> players, List<String> chain,
        String currentPlayerId, Instant deadline, Instant serverTime, String winnerId, Rejection rejection,
        String error, long seq) {

    public enum Status { LOBBY, PLAYING, FINISHED }

    /** @param away their connection dropped; they have {@link Rooms#RECONNECT_GRACE} to come back before they leave */
    public record Member(String id, String nickname, boolean out, boolean away) {
    }

    /** "You are in no room." */
    static RoomView none(Instant now) {
        return new RoomView(null, null, null, List.of(), List.of(), null, null, now, null, null, null, 0);
    }

    /** "Your request failed." */
    static RoomView failed(String error, Instant now) {
        return new RoomView(null, null, null, List.of(), List.of(), null, null, now, null, null, error, 0);
    }
}
