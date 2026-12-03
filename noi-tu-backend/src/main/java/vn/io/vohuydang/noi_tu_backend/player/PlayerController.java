package vn.io.vohuydang.noi_tu_backend.player;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.Valid;

@RestController
class PlayerController {

    private final PlayerService playerService;

    PlayerController(PlayerService playerService) {
        this.playerService = playerService;
    }

    /** Creates a guest: a player with a nickname and no login. */
    @PostMapping("/api/players")
    @ResponseStatus(HttpStatus.CREATED)
    SignedInPlayer createGuest(@Valid @RequestBody CreateGuestRequest request) {
        return playerService.createGuest(request.nickname());
    }

    /** Signs in after a provider login: swaps the one-time code from the {@code #login=} fragment for a token. */
    @PostMapping("/api/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    SignedInPlayer redeemLoginCode(@Valid @RequestBody RedeemLoginCodeRequest request) {
        return playerService.redeemLoginCode(request.code())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Login code is invalid or expired"));
    }

    /** The player whose token came with the request. Without a valid token Spring Security answers 401 before this runs. */
    @GetMapping("/api/me")
    CurrentPlayer me(@AuthenticationPrincipal PlayerPrincipal me) {
        return new CurrentPlayer(me.id(), me.nickname());
    }
}
