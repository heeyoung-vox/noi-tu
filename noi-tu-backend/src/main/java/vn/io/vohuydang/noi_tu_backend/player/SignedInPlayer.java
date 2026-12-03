package vn.io.vohuydang.noi_tu_backend.player;

import java.util.UUID;

/** A player plus a fresh token. The browser keeps {@code token} and sends it on later requests. */
public record SignedInPlayer(UUID id, String nickname, String token) {
}
