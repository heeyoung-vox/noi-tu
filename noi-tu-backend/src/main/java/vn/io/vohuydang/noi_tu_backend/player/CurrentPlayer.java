package vn.io.vohuydang.noi_tu_backend.player;

import java.util.List;
import java.util.UUID;

/** Response of GET /api/me. {@code providers} is empty for a guest, e.g. {@code ["google"]} for an account. */
public record CurrentPlayer(UUID id, String nickname, List<String> providers) {
}
