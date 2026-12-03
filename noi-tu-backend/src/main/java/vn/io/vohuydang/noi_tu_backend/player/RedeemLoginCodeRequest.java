package vn.io.vohuydang.noi_tu_backend.player;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body of POST /api/sessions: the one-time code from the {@code #login=} fragment. */
public record RedeemLoginCodeRequest(@NotBlank @Size(max = 100) String code) {
}
