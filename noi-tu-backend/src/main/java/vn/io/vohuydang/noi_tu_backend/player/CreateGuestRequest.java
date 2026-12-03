package vn.io.vohuydang.noi_tu_backend.player;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/players. The nickname is tidied in the constructor (NFC, single spaces, trimmed),
 * so validation checks the value that will be saved, not what was typed.
 */
public record CreateGuestRequest(
        @NotBlank
        @Size(min = Nicknames.MIN_LENGTH, max = Nicknames.MAX_LENGTH)
        @Pattern(regexp = Nicknames.ALLOWED, message = "may only contain letters, digits, spaces and . _ -")
        String nickname) {

    public CreateGuestRequest {
        if (nickname != null) {
            nickname = Nicknames.tidy(nickname);
        }
    }
}
