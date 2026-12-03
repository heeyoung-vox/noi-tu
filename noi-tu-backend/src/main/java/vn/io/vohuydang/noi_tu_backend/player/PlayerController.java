package vn.io.vohuydang.noi_tu_backend.player;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthentication;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.Valid;

@RestController
class PlayerController {

    private static final String INVALID_CODE = "Login code is invalid or expired";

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

    /** Signs in with the one-time code from the {@code #login=} fragment. */
    @PostMapping("/api/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    SignedInPlayer redeemLoginCode(@Valid @RequestBody RedeemLoginCodeRequest request) {
        return playerService.redeemLoginCode(request.code())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, INVALID_CODE));
    }

    /** Signs out this device: its token stops working. */
    @DeleteMapping("/api/sessions/current")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void signOut(BearerTokenAuthentication authentication) {
        playerService.signOut(authentication.getToken().getTokenValue());
    }

    /** The player whose token came with the request. Without a valid token Spring Security answers 401 before this runs. */
    @GetMapping("/api/me")
    CurrentPlayer me(@AuthenticationPrincipal PlayerPrincipal me) {
        return new CurrentPlayer(me.id(), me.nickname(), playerService.providersOf(me.id()));
    }

    /** Adds the provider account from the {@code #login=} code to the signed-in player (a guest saving itself). */
    @PostMapping("/api/me/logins")
    CurrentPlayer linkLogin(@AuthenticationPrincipal PlayerPrincipal me, @Valid @RequestBody RedeemLoginCodeRequest request) {
        return switch (playerService.linkLogin(me.id(), request.code())) {
            case LinkResult.Linked linked -> linked.player();
            case LinkResult.BelongsToAnotherPlayer other -> throw belongsToAnotherPlayer(other);
            case LinkResult.InvalidCode _ -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, INVALID_CODE);
        };
    }

    private static ErrorResponseException belongsToAnotherPlayer(LinkResult.BelongsToAnotherPlayer other) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "This account already signs in to another player");
        problem.setProperty("nickname", other.nickname());
        problem.setProperty("switchCode", other.switchCode());
        return new ErrorResponseException(HttpStatus.CONFLICT, problem, null);
    }
}
