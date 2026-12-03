package vn.io.vohuydang.noi_tu_backend.player;

import java.util.UUID;

/** Response of GET /api/me. */
public record CurrentPlayer(UUID id, String nickname) {
}
