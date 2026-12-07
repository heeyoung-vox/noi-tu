package vn.io.vohuydang.noi_tu_backend.daily;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import vn.io.vohuydang.noi_tu_backend.player.PlayerPrincipal;
import vn.io.vohuydang.noi_tu_backend.player.PlayerTokenIntrospector;

/** A real STOMP client starts the daily challenge. Only the token lookup is replaced. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class DailyConnectionTest {

    @LocalServerPort
    private int port;

    @MockitoBean
    private PlayerTokenIntrospector introspector;

    @Autowired
    private DailyChallenge challenge;

    private StompSession session;

    @AfterEach
    void disconnect() {
        if (session != null && session.isConnected()) {
            session.disconnect();
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void startingTheDailyOpensTheChainWithTodaysWord() throws Exception {
        given(introspector.introspect("good-token")).willReturn(new PlayerPrincipal(UUID.randomUUID(), "Huy"));
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new JacksonJsonMessageConverter());
        StompHeaders stomp = new StompHeaders();
        stomp.add("Authorization", "Bearer good-token");
        WebSocketHttpHeaders handshake = new WebSocketHttpHeaders();
        handshake.setOrigin("http://localhost:5173");
        session = client.connectAsync("ws://localhost:" + port + "/ws", handshake, stomp,
                new StompSessionHandlerAdapter() { }).get(10, SECONDS);

        BlockingQueue<Map<String, Object>> views = new LinkedBlockingQueue<>();
        session.subscribe("/user/queue/solo", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return Map.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                views.add((Map<String, Object>) payload);
            }
        });
        session.send("/app/daily/start", Map.of());

        Map<String, Object> view = views.poll(10, SECONDS);
        assertThat(view).isNotNull();
        assertThat((List<String>) view.get("chain")).containsExactly(challenge.startWord(challenge.today()).toString());
        assertThat(view).containsEntry("turn", "YOU").containsEntry("daily", true);
    }
}
