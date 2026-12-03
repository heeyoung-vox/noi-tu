package vn.io.vohuydang.noi_tu_backend;

import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.StompSubProtocolErrorHandler;

/**
 * Builds the STOMP ERROR frame sent before the server closes a connection. Spring wraps the real cause in a
 * generic "Failed to send message" exception; for a sign-in problem we send the real reason, so the page can tell
 * "your token is no longer valid" from other errors. Other errors keep the generic text, which leaks nothing.
 */
@Component
class StompErrors extends StompSubProtocolErrorHandler {

    static final String UNAUTHORIZED = "Unauthorized";

    @Override
    public Message<byte[]> handleClientMessageProcessingError(Message<byte[]> clientMessage, Throwable ex) {
        if (ex.getCause() instanceof AuthenticationException signInProblem) {
            StompHeaderAccessor error = StompHeaderAccessor.create(StompCommand.ERROR);
            // No ":" in the text: STOMP escapes it as "\c", and a client that never connected may not unescape it.
            error.setMessage(UNAUTHORIZED + " - " + signInProblem.getMessage());
            return MessageBuilder.createMessage(new byte[0], error.getMessageHeaders());
        }
        return super.handleClientMessageProcessingError(clientMessage, ex);
    }
}
