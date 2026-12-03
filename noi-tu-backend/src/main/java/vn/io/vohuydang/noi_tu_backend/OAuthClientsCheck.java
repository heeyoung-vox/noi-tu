package vn.io.vohuydang.noi_tu_backend;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.stereotype.Component;

/**
 * Stops the app at startup if a sign-in provider has no real client id or secret.
 * Spring Boot binds {@code spring.security.oauth2.client.*} leniently: a missing {@code ${GOOGLE_CLIENT_ID}} is kept
 * as that literal text, the app starts, and sign-in only fails when a player clicks the button.
 */
@Component
class OAuthClientsCheck implements InitializingBean {

    private final InMemoryClientRegistrationRepository clients;

    OAuthClientsCheck(InMemoryClientRegistrationRepository clients) {
        this.clients = clients;
    }

    @Override
    public void afterPropertiesSet() {
        for (ClientRegistration client : clients) {
            requireSet(client, "client id", client.getClientId());
            requireSet(client, "client secret", client.getClientSecret());
        }
    }

    private static void requireSet(ClientRegistration client, String what, String value) {
        if (value == null || value.isBlank() || value.startsWith("${")) {
            throw new IllegalStateException("Sign-in provider '%s' has no %s (got '%s'). Set it in .env locally or /etc/noitu/noitu.env on the server."
                    .formatted(client.getRegistrationId(), what, value));
        }
    }
}
