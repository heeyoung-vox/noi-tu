package vn.io.vohuydang.noi_tu_backend.player;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class PlayerServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-03T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final VerifiedLogin GOOGLE_ACCOUNT = new VerifiedLogin("google", "1098765", "Huy");

    private final PlayerRepository players = mock(PlayerRepository.class);
    private final PlayerTokenRepository tokens = mock(PlayerTokenRepository.class);
    private final PlayerLoginRepository logins = mock(PlayerLoginRepository.class);
    private final LoginCodes loginCodes = new LoginCodes(CLOCK);
    private final PlayerService service = new PlayerService(players, tokens, logins, loginCodes, CLOCK);

    @BeforeEach
    void saveReturnsWhatItIsGiven() {
        given(players.save(any(Player.class))).willAnswer(call -> call.getArgument(0));
        given(tokens.save(any(PlayerToken.class))).willAnswer(call -> call.getArgument(0));
        given(logins.save(any(PlayerLogin.class))).willAnswer(call -> call.getArgument(0));
    }

    @Test
    void savesTheGuestAndOnlyTheHashOfItsToken() {
        SignedInPlayer signedIn = service.createGuest("Huy");

        ArgumentCaptor<Player> player = ArgumentCaptor.forClass(Player.class);
        verify(players).save(player.capture());
        assertThat(player.getValue().getId()).isEqualTo(signedIn.id());
        assertThat(player.getValue().getNickname()).isEqualTo("Huy");
        assertThat(player.getValue().getCreatedAt()).isEqualTo(NOW);

        ArgumentCaptor<PlayerToken> token = ArgumentCaptor.forClass(PlayerToken.class);
        verify(tokens).save(token.capture());
        assertThat(token.getValue().getPlayer()).isSameAs(player.getValue());
        assertThat(token.getValue().getCreatedAt()).isEqualTo(NOW);
        assertThat(token.getValue().getId())
                .isEqualTo(Tokens.hash(signedIn.token()))
                .matches("[0-9a-f]{64}")
                .isNotEqualTo(signedIn.token());
    }

    @Test
    void tokensAre256RandomBitsInUrlSafeText() {
        String token = service.createGuest("Huy").token();

        assertThat(token).hasSize(43).matches("[A-Za-z0-9_-]+");
        assertThat(service.createGuest("Huy").token()).isNotEqualTo(token);
    }

    @Test
    void sameNicknameMakesTwoDifferentPlayers() {
        assertThat(service.createGuest("Huy").id()).isNotEqualTo(service.createGuest("Huy").id());
    }

    @Test
    void findsThePlayerByTheHashOfTheToken() {
        Player player = new Player("Huy", NOW);
        given(tokens.findWithPlayer(Tokens.hash("abc")))
                .willReturn(Optional.of(new PlayerToken(Tokens.hash("abc"), player, NOW)));

        assertThat(service.findByToken("abc")).containsSame(player);
        assertThat(service.findByToken("unknown")).isEmpty();
    }

    @Test
    void signingInWithANewProviderAccountCreatesAPlayerNamedAfterIt() {
        given(logins.findById(GOOGLE_ACCOUNT.key())).willReturn(Optional.empty());

        SignedInPlayer signedIn = service.redeemLoginCode(loginCodes.issue(
                new VerifiedLogin("google", "1098765", "Võ Huy Đặng 🎮"))).orElseThrow();

        ArgumentCaptor<Player> player = ArgumentCaptor.forClass(Player.class);
        verify(players).save(player.capture());
        assertThat(player.getValue().getNickname()).isEqualTo("Võ Huy Đặng");
        assertThat(signedIn.id()).isEqualTo(player.getValue().getId());
        ArgumentCaptor<PlayerLogin> login = ArgumentCaptor.forClass(PlayerLogin.class);
        verify(logins).save(login.capture());
        assertThat(login.getValue().getId()).isEqualTo(GOOGLE_ACCOUNT.key());
        assertThat(login.getValue().getPlayer()).isSameAs(player.getValue());
    }

    @Test
    void signingInWithAKnownProviderAccountUsesItsPlayer() {
        Player existing = accountPlayer("Huy");

        SignedInPlayer signedIn = service.redeemLoginCode(loginCodes.issue(GOOGLE_ACCOUNT)).orElseThrow();

        verify(players, never()).save(any());
        verify(logins, never()).save(any());
        assertThat(signedIn.id()).isEqualTo(existing.getId());
        assertThat(signedIn.nickname()).isEqualTo("Huy");
    }

    @Test
    void aLoginCodeWorksOnce() {
        accountPlayer("Huy");
        String code = loginCodes.issue(GOOGLE_ACCOUNT);

        assertThat(service.redeemLoginCode(code)).isPresent();
        assertThat(service.redeemLoginCode(code)).isEmpty();
        assertThat(service.redeemLoginCode("made-up")).isEmpty();
    }

    @Test
    void aGuestSavesItselfByLinkingANewProviderAccount() {
        Player guest = new Player("Khách", NOW);
        given(players.findById(guest.getId())).willReturn(Optional.of(guest));
        given(logins.findById(GOOGLE_ACCOUNT.key())).willReturn(Optional.empty());
        given(logins.findProviders(guest.getId())).willReturn(List.of("google"));

        LinkResult result = service.linkLogin(guest.getId(), loginCodes.issue(GOOGLE_ACCOUNT));

        ArgumentCaptor<PlayerLogin> login = ArgumentCaptor.forClass(PlayerLogin.class);
        verify(logins).save(login.capture());
        assertThat(login.getValue().getPlayer()).isSameAs(guest);
        verify(players, never()).save(any());
        assertThat(result).isEqualTo(new LinkResult.Linked(new CurrentPlayer(guest.getId(), "Khách", List.of("google"))));
    }

    @Test
    void linkingAnAccountThePlayerAlreadyHasChangesNothing() {
        Player existing = accountPlayer("Huy");
        given(logins.findProviders(existing.getId())).willReturn(List.of("google"));

        LinkResult result = service.linkLogin(existing.getId(), loginCodes.issue(GOOGLE_ACCOUNT));

        verify(logins, never()).save(any());
        assertThat(result).isInstanceOf(LinkResult.Linked.class);
    }

    @Test
    void linkingAnAccountOfAnotherPlayerIsRefusedWithACodeToSwitchToIt() {
        Player other = accountPlayer("Huy");
        Player guest = new Player("Khách", NOW);
        given(players.findById(guest.getId())).willReturn(Optional.of(guest));

        LinkResult result = service.linkLogin(guest.getId(), loginCodes.issue(GOOGLE_ACCOUNT));

        verify(logins, never()).save(any());
        LinkResult.BelongsToAnotherPlayer conflict = (LinkResult.BelongsToAnotherPlayer) result;
        assertThat(conflict.nickname()).isEqualTo("Huy");
        assertThat(service.redeemLoginCode(conflict.switchCode())).get()
                .extracting(SignedInPlayer::id).isEqualTo(other.getId());
    }

    @Test
    void linkingWithABadCodeIsInvalid() {
        assertThat(service.linkLogin(java.util.UUID.randomUUID(), "made-up")).isEqualTo(new LinkResult.InvalidCode());
    }

    @Test
    void signingOutDeletesOnlyThisToken() {
        service.signOut("abc");

        verify(tokens).deleteById(Tokens.hash("abc"));
    }

    /** A player that GOOGLE_ACCOUNT already signs in to. */
    private Player accountPlayer(String nickname) {
        Player player = new Player(nickname, NOW);
        given(logins.findById(GOOGLE_ACCOUNT.key())).willReturn(Optional.of(new PlayerLogin(GOOGLE_ACCOUNT.key(), player, NOW)));
        given(players.findById(player.getId())).willReturn(Optional.of(player));
        return player;
    }
}
