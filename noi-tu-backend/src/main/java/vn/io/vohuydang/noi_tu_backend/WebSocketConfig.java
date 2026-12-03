package vn.io.vohuydang.noi_tu_backend;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * STOMP over a plain WebSocket at {@code /ws}.
 * The page sends to {@code /app/...} (handled by {@code @MessageMapping} methods) and listens on
 * {@code /user/queue/...} (messages for this player only).
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    /** Both sides send a heartbeat every 10 seconds, so a phone that silently dropped off is noticed. */
    private static final long[] HEARTBEAT_MS = {10_000, 10_000};

    private final String[] allowedOrigins;
    private final StompAuthentication stompAuthentication;
    private final StompErrors stompErrors;

    WebSocketConfig(@Value("${app.cors.allowed-origins}") String[] allowedOrigins, StompAuthentication stompAuthentication,
            StompErrors stompErrors) {
        this.allowedOrigins = allowedOrigins;
        this.stompAuthentication = stompAuthentication;
        this.stompErrors = stompErrors;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // Only our own pages may open the connection (checked on the handshake's Origin header).
        registry.addEndpoint("/ws").setAllowedOrigins(allowedOrigins);
        registry.setErrorHandler(stompErrors);
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        ThreadPoolTaskScheduler heartbeats = new ThreadPoolTaskScheduler();
        heartbeats.setPoolSize(1);
        heartbeats.setThreadNamePrefix("stomp-heartbeat-");
        heartbeats.initialize();

        registry.setApplicationDestinationPrefixes("/app");
        registry.enableSimpleBroker("/queue").setHeartbeatValue(HEARTBEAT_MS).setTaskScheduler(heartbeats);
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(stompAuthentication);
    }
}
