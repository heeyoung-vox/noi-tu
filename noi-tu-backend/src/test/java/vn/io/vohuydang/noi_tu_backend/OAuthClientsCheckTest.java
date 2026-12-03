package vn.io.vohuydang.noi_tu_backend;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;

class OAuthClientsCheckTest {

    private static ClientRegistration facebook(String clientId, String clientSecret) {
        return CommonOAuth2Provider.FACEBOOK.getBuilder("facebook").clientId(clientId).clientSecret(clientSecret).build();
    }

    private static OAuthClientsCheck check(ClientRegistration client) {
        return new OAuthClientsCheck(new InMemoryClientRegistrationRepository(client));
    }

    @Test
    void passesWhenEveryProviderHasItsValues() {
        assertThatCode(() -> check(facebook("1234567890", "s3cret")).afterPropertiesSet()).doesNotThrowAnyException();
    }

    @Test
    void stopsStartupWhenAnEnvironmentVariableIsMissing() {
        assertThatThrownBy(() -> check(facebook("${FACEBOOK_CLIENT_ID}", "s3cret")).afterPropertiesSet())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("'facebook' has no client id");
    }

    @Test
    void stopsStartupWhenTheSecretIsBlank() {
        assertThatThrownBy(() -> check(facebook("1234567890", " ")).afterPropertiesSet())
                .hasMessageContaining("'facebook' has no client secret");
    }
}
