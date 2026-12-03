package vn.io.vohuydang.noi_tu_backend;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.server.resource.introspection.BadOpaqueTokenException;
import org.springframework.stereotype.Component;

import vn.io.vohuydang.noi_tu_backend.player.PlayerTokenIntrospector;

/**
 * Checks the player's token once, on the STOMP CONNECT frame. Browsers can't add an {@code Authorization} header to
 * the WebSocket handshake, so the page puts it in the CONNECT frame's headers instead. A missing or unknown token
 * makes Spring answer with a STOMP ERROR frame (see {@link StompErrors}) and close the connection. Every later frame
 * on this connection carries the player as its user.
 */
@Component
class StompAuthentication implements ChannelInterceptor {

    private static final String BEARER = "Bearer ";

    private final PlayerTokenIntrospector introspector;

    StompAuthentication(PlayerTokenIntrospector introspector) {
        this.introspector = introspector;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor stomp = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (stomp != null && StompCommand.CONNECT.equals(stomp.getCommand())) {
            String header = stomp.getFirstNativeHeader("Authorization");
            if (header == null || !header.startsWith(BEARER)) {
                throw new BadCredentialsException("Missing bearer token");
            }
            try {
                stomp.setUser(introspector.introspect(header.substring(BEARER.length())));
            } catch (BadOpaqueTokenException e) {
                throw new BadCredentialsException(e.getMessage(), e);
            }
        }
        return message;
    }
}
