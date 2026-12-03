package vn.io.vohuydang.noi_tu_backend.player;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import vn.io.vohuydang.noi_tu_backend.SecurityConfig;

/** Facebook sign-in with its profile on, as it will run once the Meta app exists. */
@WebMvcTest(PlayerController.class)
@ActiveProfiles("facebook")
@Import({SecurityConfig.class, PlayerTokenIntrospector.class})
class FacebookSignInTest {

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private PlayerService playerService;

    @MockitoBean
    private ProviderLoginSuccessHandler providerLoginSuccess;

    @Test
    void redirectsToACurrentGraphApiVersionAskingOnlyForThePublicProfile() {
        assertThat(mvc.get().uri("/oauth2/authorization/facebook"))
                .hasStatus(HttpStatus.FOUND)
                .redirectedUrl()
                .startsWith("https://www.facebook.com/v26.0/dialog/oauth?")
                .contains("scope=public_profile&")
                .contains("redirect_uri=http://localhost/login/oauth2/code/facebook");
    }
}
