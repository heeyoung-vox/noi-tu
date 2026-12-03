package vn.io.vohuydang.noi_tu_backend.player;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import vn.io.vohuydang.noi_tu_backend.SecurityConfig;

@WebMvcTest(PlayerController.class)
@Import({SecurityConfig.class, PlayerTokenIntrospector.class})
class PlayerControllerTest {

    private static final UUID ID = UUID.fromString("3f2a9c1e-0000-4000-8000-000000000001");

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private PlayerService playerService;

    @MockitoBean
    private ProviderLoginSuccessHandler providerLoginSuccess;

    private MvcTestResult post(String json) {
        return mvc.post().uri("/api/players").contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    @Test
    void createsAGuestAndReturns201WithTheToken() {
        given(playerService.createGuest("Huy")).willReturn(new SignedInPlayer(ID, "Huy", "secret-token"));

        assertThat(post("""
                {"nickname": "Huy"}
                """))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson().isStrictlyEqualTo("""
                        {"id": "3f2a9c1e-0000-4000-8000-000000000001", "nickname": "Huy", "token": "secret-token"}
                        """);
    }

    @Test
    void tidiesTheNicknameBeforeSaving() {
        given(playerService.createGuest("Huy Đặng")).willReturn(new SignedInPlayer(ID, "Huy Đặng", "t"));

        assertThat(post("""
                {"nickname": "  Huy \\t  Đặng  "}
                """)).hasStatus(HttpStatus.CREATED);
        verify(playerService).createGuest("Huy Đặng");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"nickname\": null}",
            "{\"nickname\": \"   \"}",
            "{\"nickname\": \" a \"}",
            "{\"nickname\": \"a very long nickname indeed\"}",
            "{\"nickname\": \"<script>\"}",
            "not json",
    })
    void rejectsABadNicknameWith400(String body) {
        assertThat(post(body)).hasStatus(HttpStatus.BAD_REQUEST).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        verify(playerService, never()).createGuest(anyString());
    }

    @Test
    void meReturnsThePlayerWhoseTokenCameWithTheRequest() {
        Player player = new Player("Huy", Instant.parse("2026-12-03T10:00:00Z"));
        given(playerService.findByToken("good-token")).willReturn(Optional.of(player));
        given(playerService.providersOf(player.getId())).willReturn(List.of("google"));

        assertThat(mvc.get().uri("/api/me").header(HttpHeaders.AUTHORIZATION, "Bearer good-token"))
                .hasStatusOk()
                .bodyJson().isStrictlyEqualTo("""
                        {"id": "%s", "nickname": "Huy", "providers": ["google"]}
                        """.formatted(player.getId()));
    }

    @Test
    void meWithoutATokenIs401AndSaysABearerTokenIsNeeded() {
        MvcTestResult result = mvc.get().uri("/api/me").exchange();

        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(result.getResponse().getHeader(HttpHeaders.WWW_AUTHENTICATE)).startsWith("Bearer");
    }

    @Test
    void aBrowserOpeningAnApiUrlWithoutATokenGets401NotARedirectToGoogle() {
        assertThat(mvc.get().uri("/api/me").accept(MediaType.TEXT_HTML))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void meWithAnUnknownTokenIs401() {
        given(playerService.findByToken("revoked")).willReturn(Optional.empty());

        assertThat(mvc.get().uri("/api/me").header(HttpHeaders.AUTHORIZATION, "Bearer revoked"))
                .hasStatus(HttpStatus.UNAUTHORIZED)
                .headers().containsHeader(HttpHeaders.WWW_AUTHENTICATE);
    }

    @Test
    void creatingAGuestNeedsNoToken() {
        given(playerService.createGuest("Huy")).willReturn(new SignedInPlayer(ID, "Huy", "t"));

        assertThat(post("""
                {"nickname": "Huy"}
                """)).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void anyOtherPathNeedsAToken() {
        assertThat(mvc.get().uri("/api/players")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void aLoginCodeIsSwappedForATokenWithoutNeedingOne() {
        given(playerService.redeemLoginCode("one-time-code")).willReturn(Optional.of(new SignedInPlayer(ID, "Huy", "secret-token")));

        assertThat(mvc.post().uri("/api/sessions").contentType(MediaType.APPLICATION_JSON).content("""
                {"code": "one-time-code"}
                """))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson().isStrictlyEqualTo("""
                        {"id": "3f2a9c1e-0000-4000-8000-000000000001", "nickname": "Huy", "token": "secret-token"}
                        """);
    }

    @Test
    void anUnknownOrUsedLoginCodeIs400() {
        given(playerService.redeemLoginCode("used")).willReturn(Optional.empty());

        assertThat(mvc.post().uri("/api/sessions").contentType(MediaType.APPLICATION_JSON).content("""
                {"code": "used"}
                """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.detail").isEqualTo("Login code is invalid or expired");
    }

    @Test
    void startingGoogleSignInRedirectsToGoogle() {
        assertThat(mvc.get().uri("/oauth2/authorization/google"))
                .hasStatus(HttpStatus.FOUND)
                .redirectedUrl().startsWith("https://accounts.google.com/o/oauth2/v2/auth?");
    }

    @Test
    void facebookIsOffWithoutItsProfile() {
        MvcTestResult result = mvc.get().uri("/oauth2/authorization/facebook").exchange();

        assertThat(result.getResponse().getRedirectedUrl()).isNull();
    }

    @Test
    void aGuestLinksAProviderAccountToItself() {
        Player guest = signedIn("guest-token", "Khách");
        given(playerService.linkLogin(guest.getId(), "one-time-code"))
                .willReturn(new LinkResult.Linked(new CurrentPlayer(guest.getId(), "Khách", List.of("google"))));

        assertThat(linkLogin("guest-token", "one-time-code"))
                .hasStatusOk()
                .bodyJson().isStrictlyEqualTo("""
                        {"id": "%s", "nickname": "Khách", "providers": ["google"]}
                        """.formatted(guest.getId()));
    }

    @Test
    void linkingAnAccountOfAnotherPlayerIs409WithItsNameAndACodeToSwitch() {
        Player guest = signedIn("guest-token", "Khách");
        given(playerService.linkLogin(guest.getId(), "one-time-code"))
                .willReturn(new LinkResult.BelongsToAnotherPlayer("Huy", "switch-code"));

        assertThat(linkLogin("guest-token", "one-time-code"))
                .hasStatus(HttpStatus.CONFLICT)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().satisfies(json -> {
                    assertThat(json).extractingPath("$.nickname").isEqualTo("Huy");
                    assertThat(json).extractingPath("$.switchCode").isEqualTo("switch-code");
                });
    }

    @Test
    void linkingWithABadCodeIs400() {
        Player guest = signedIn("guest-token", "Khách");
        given(playerService.linkLogin(guest.getId(), "used")).willReturn(new LinkResult.InvalidCode());

        assertThat(linkLogin("guest-token", "used")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void linkingNeedsAToken() {
        assertThat(mvc.post().uri("/api/me/logins").contentType(MediaType.APPLICATION_JSON).content("""
                {"code": "one-time-code"}
                """)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void signingOutRevokesTheTokenThatCameWithTheRequest() {
        signedIn("my-token", "Huy");

        assertThat(mvc.delete().uri("/api/sessions/current").header(HttpHeaders.AUTHORIZATION, "Bearer my-token"))
                .hasStatus(HttpStatus.NO_CONTENT);
        verify(playerService).signOut("my-token");
    }

    @Test
    void signingOutNeedsAToken() {
        assertThat(mvc.delete().uri("/api/sessions/current")).hasStatus(HttpStatus.UNAUTHORIZED);
        verify(playerService, never()).signOut(anyString());
    }

    private Player signedIn(String token, String nickname) {
        Player player = new Player(nickname, Instant.parse("2026-12-03T10:00:00Z"));
        given(playerService.findByToken(token)).willReturn(Optional.of(player));
        return player;
    }

    private MvcTestResult linkLogin(String token, String code) {
        return mvc.post().uri("/api/me/logins")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\": \"%s\"}".formatted(code))
                .exchange();
    }
}
