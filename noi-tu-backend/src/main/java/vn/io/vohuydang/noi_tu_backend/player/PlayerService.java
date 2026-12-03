package vn.io.vohuydang.noi_tu_backend.player;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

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
     * Signs in with a verified provider account: to the player it belongs to, or to a new player named after it.
     * Empty if the code is unknown, used or expired.
     */
    @Transactional
    public Optional<SignedInPlayer> redeemLoginCode(String code) {
        return loginCodes.redeem(code).map(this::findOrCreatePlayer).map(this::issueToken);
    }

    /** Adds a verified provider account to this player, so a guest can sign in again from any device. */
    @Transactional
    public LinkResult linkLogin(UUID playerId, String code) {
        Optional<VerifiedLogin> verified = loginCodes.redeem(code);
        if (verified.isEmpty()) {
            return new LinkResult.InvalidCode();
        }
        VerifiedLogin login = verified.get();
        Player player = players.findById(playerId).orElseThrow();
        Optional<Player> owner = logins.findById(login.key()).map(PlayerLogin::getPlayer);
        if (owner.isEmpty()) {
            logins.save(new PlayerLogin(login.key(), player, clock.instant()));
        } else if (!owner.get().getId().equals(playerId)) {
            return new LinkResult.BelongsToAnotherPlayer(owner.get().getNickname(), loginCodes.issue(login));
        }
        return new LinkResult.Linked(new CurrentPlayer(player.getId(), player.getNickname(), providersOf(playerId)));
    }

    /** Which providers can sign in to this player. Empty for a guest. */
    public List<String> providersOf(UUID playerId) {
        return logins.findProviders(playerId);
    }

    /** Makes this token stop working. Other devices stay signed in. */
    @Transactional
    public void signOut(String token) {
        tokens.deleteById(Tokens.hash(token));
    }

    /** The player this token belongs to, or empty if the token is unknown or was revoked. */
    public Optional<Player> findByToken(String token) {
        return tokens.findWithPlayer(Tokens.hash(token)).map(PlayerToken::getPlayer);
    }

    private Player findOrCreatePlayer(VerifiedLogin login) {
        return logins.findById(login.key())
                .map(PlayerLogin::getPlayer)
                .orElseGet(() -> {
                    Player created = players.save(new Player(Nicknames.fromDisplayName(login.displayName()), clock.instant()));
                    logins.save(new PlayerLogin(login.key(), created, clock.instant()));
                    return created;
                });
    }

    /** Every way of signing in ends here: a new token for this device. The token is returned once and never stored. */
    private SignedInPlayer issueToken(Player player) {
        String token = Tokens.newToken();
        tokens.save(new PlayerToken(Tokens.hash(token), player, clock.instant()));
        return new SignedInPlayer(player.getId(), player.getNickname(), token);
    }
}
