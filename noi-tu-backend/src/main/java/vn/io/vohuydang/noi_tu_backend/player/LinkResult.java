package vn.io.vohuydang.noi_tu_backend.player;

/** What happened when a signed-in player tried to add a provider account to itself. */
sealed interface LinkResult {

    /** The account now signs in to this player (or already did). */
    record Linked(CurrentPlayer player) implements LinkResult {
    }

    /** The account already signs in to another player. {@code switchCode} signs in to that player instead. */
    record BelongsToAnotherPlayer(String nickname, String switchCode) implements LinkResult {
    }

    record InvalidCode() implements LinkResult {
    }
}
