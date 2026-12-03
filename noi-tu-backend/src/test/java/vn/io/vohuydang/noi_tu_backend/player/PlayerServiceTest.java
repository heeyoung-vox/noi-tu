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
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class PlayerServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-03T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final PlayerLogin.Key GOOGLE_ACCOUNT = new PlayerLogin.Key("google", "1098765");

    private final PlayerRepository players = mock(PlayerRepository.class);
    private final PlayerTokenRepository tokens = mock(PlayerTokenRepository.class);
    private final PlayerLoginRepository logins = mock(PlayerLoginRepository.class);
    private final PlayerService service = new PlayerService(players, tokens, logins, new LoginCodes(CLOCK), CLOCK);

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
    void aNewProviderAccountCreatesAPlayerNamedAfterItAndLinksTheAccount() {
        given(logins.findById(GOOGLE_ACCOUNT)).willReturn(Optional.empty());

        String code = service.startProviderSignIn("google", "1098765", "Võ Huy Đặng 🎮");

        ArgumentCaptor<Player> player = ArgumentCaptor.forClass(Player.class);
        verify(players).save(player.capture());
        assertThat(player.getValue().getNickname()).isEqualTo("Võ Huy Đặng");
        ArgumentCaptor<PlayerLogin> login = ArgumentCaptor.forClass(PlayerLogin.class);
        verify(logins).save(login.capture());
        assertThat(login.getValue().getId()).isEqualTo(GOOGLE_ACCOUNT);
        assertThat(login.getValue().getPlayer()).isSameAs(player.getValue());

        given(players.findById(player.getValue().getId())).willReturn(Optional.of(player.getValue()));
        assertThat(service.redeemLoginCode(code)).get()
                .extracting(SignedInPlayer::id).isEqualTo(player.getValue().getId());
    }

    @Test
    void aKnownProviderAccountSignsInToItsExistingPlayer() {
        Player existing = new Player("Huy", NOW);
        given(logins.findById(GOOGLE_ACCOUNT)).willReturn(Optional.of(new PlayerLogin(GOOGLE_ACCOUNT, existing, NOW)));
        given(players.findById(existing.getId())).willReturn(Optional.of(existing));

        String code = service.startProviderSignIn("google", "1098765", "A New Google Name");

        verify(players, never()).save(any());
        verify(logins, never()).save(any());
        SignedInPlayer signedIn = service.redeemLoginCode(code).orElseThrow();
        assertThat(signedIn.id()).isEqualTo(existing.getId());
        assertThat(signedIn.nickname()).isEqualTo("Huy");
    }

    @Test
    void aLoginCodeWorksOnce() {
        Player existing = new Player("Huy", NOW);
        given(logins.findById(GOOGLE_ACCOUNT)).willReturn(Optional.of(new PlayerLogin(GOOGLE_ACCOUNT, existing, NOW)));
        given(players.findById(existing.getId())).willReturn(Optional.of(existing));
        String code = service.startProviderSignIn("google", "1098765", "Huy");

        assertThat(service.redeemLoginCode(code)).isPresent();
        assertThat(service.redeemLoginCode(code)).isEmpty();
        assertThat(service.redeemLoginCode("made-up")).isEmpty();
    }
}
