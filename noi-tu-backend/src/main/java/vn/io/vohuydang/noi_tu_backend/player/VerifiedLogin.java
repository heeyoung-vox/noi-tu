package vn.io.vohuydang.noi_tu_backend.player;

/**
 * A provider account that has just proven who it is, not yet attached to any player.
 * The page decides what to do with it: sign in with it, or add it to the guest it is playing as.
 */
record VerifiedLogin(String provider, String subject, String displayName) {

    PlayerLogin.Key key() {
        return new PlayerLogin.Key(provider, subject);
    }
}
