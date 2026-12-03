package vn.io.vohuydang.noi_tu_backend.player;

import java.time.Clock;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlayerService {

    private final PlayerRepository players;
    private final PlayerTokenRepository tokens;
    private final PlayerLoginRepository logins;
    private final LoginCodes loginCodes;
    private final Clock clock;

    PlayerService(PlayerRepository players, PlayerTokenRepository tokens, PlayerLoginRepository logins,
            LoginCodes loginCodes, Clock clock) {
        this.players = players;
        this.tokens = tokens;
        this.logins = logins;
        this.loginCodes = loginCodes;
        this.clock = clock;
    }

    /** Saves a new guest and signs it in. */
    @Transactional
    public SignedInPlayer createGuest(String nickname) {
        return issueToken(players.save(new Player(nickname, clock.instant())));
    }

    /**
     * After a provider confirmed who someone is: finds the player for that account, or creates one named after it,
     * and returns a one-time code for the page to swap for a token.
     */
    @Transactional
    public String startProviderSignIn(String provider, String subject, String displayName) {
        PlayerLogin.Key key = new PlayerLogin.Key(provider, subject);
        Player player = logins.findById(key)
                .map(PlayerLogin::getPlayer)
                .orElseGet(() -> {
                    Player created = players.save(new Player(Nicknames.fromDisplayName(displayName), clock.instant()));
                    logins.save(new PlayerLogin(key, created, clock.instant()));
                    return created;
                });
        return loginCodes.issue(player.getId());
    }

    /** Swaps a one-time login code for a token. Empty if the code is unknown, used or expired. */
    @Transactional
    public Optional<SignedInPlayer> redeemLoginCode(String code) {
        return loginCodes.redeem(code).flatMap(players::findById).map(this::issueToken);
    }

    /** The player this token belongs to, or empty if the token is unknown or was revoked. */
    public Optional<Player> findByToken(String token) {
        return tokens.findWithPlayer(Tokens.hash(token)).map(PlayerToken::getPlayer);
    }

    /** Every way of signing in ends here: a new token for this device. The token is returned once and never stored. */
    private SignedInPlayer issueToken(Player player) {
        String token = Tokens.newToken();
        tokens.save(new PlayerToken(Tokens.hash(token), player, clock.instant()));
        return new SignedInPlayer(player.getId(), player.getNickname(), token);
    }
}
