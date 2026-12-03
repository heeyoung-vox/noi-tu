package vn.io.vohuydang.noi_tu_backend;

import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;

import vn.io.vohuydang.noi_tu_backend.player.PlayerTokenIntrospector;
import vn.io.vohuydang.noi_tu_backend.player.ProviderLoginSuccessHandler;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, PlayerTokenIntrospector introspector,
            ProviderLoginSuccessHandler providerLoginSuccess, @Value("${app.frontend-url}") String frontendUrl) {
        return http
                // Uses the CORS rules from WebConfig, and answers preflight requests before any token check.
                .cors(Customizer.withDefaults())
                // CSRF attacks ride on cookies the browser sends by itself. We authenticate with a header the page
                // must add on purpose, so there is nothing to forge.
                .csrf(csrf -> csrf.disable())
                // Our own security context is never kept in a session. Provider sign-in still uses a short-lived
                // session for its "state" between the redirect and the callback; the success handler ends it.
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(GET, "/actuator/health", "/api/words/check").permitAll()
                        .requestMatchers(POST, "/api/players", "/api/sessions").permitAll()
                        // Spring Boot forwards errors here; without this, a 404 would turn into a 401.
                        .requestMatchers("/error").permitAll()
                        // The WebSocket handshake. Browsers can't send our header on it, so the token is checked on the
                        // STOMP CONNECT frame instead (StompAuthentication).
                        .requestMatchers(GET, "/ws").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(server -> server.opaqueToken(token -> token.introspector(introspector)))
                // Provider sign-in: GET /oauth2/authorization/google starts it, /login/oauth2/code/google finishes it.
                .oauth2Login(login -> login
                        .successHandler(providerLoginSuccess)
                        .failureHandler((request, response, exception) ->
                                response.sendRedirect(frontendUrl + "/#login-error")))
                // Without this, oauth2Login answers a request without a token that accepts HTML (a browser opening
                // an API URL) with a redirect to Google instead of 401.
                .exceptionHandling(errors -> errors.authenticationEntryPoint(new BearerTokenAuthenticationEntryPoint()))
                .build();
    }
}
