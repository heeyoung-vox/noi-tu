package vn.io.vohuydang.noi_tu_backend.game;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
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
import org.springframework.security.oauth2.server.resource.introspection.BadOpaqueTokenException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import vn.io.vohuydang.noi_tu_backend.dictionary.Dictionary;
import vn.io.vohuydang.noi_tu_backend.player.PlayerPrincipal;
import vn.io.vohuydang.noi_tu_backend.player.PlayerTokenIntrospector;

/** A real STOMP client against the real server on a random port. Only the token lookup is replaced. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class GameConnectionTest {

    @LocalServerPort
    private int port;

    @MockitoBean
    private PlayerTokenIntrospector introspector;

    @Autowired
    private Dictionary dictionary;

    private final WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
    private StompSession session;
    private final BlockingQueue<String> errors = new LinkedBlockingQueue<>();

    GameConnectionTest() {
        client.setMessageConverter(new JacksonJsonMessageConverter());
    }

    @AfterEach
    void disconnect() {
        if (session != null && session.isConnected()) {
            session.disconnect();
        }
    }

    private CompletableFuture<StompSession> connect(String authorization, String origin) {
        StompHeaders stomp = new StompHeaders();
        if (authorization != null) {
            stomp.add("Authorization", authorization);
        }
        WebSocketHttpHeaders handshake = new WebSocketHttpHeaders();
        if (origin != null) {
            handshake.setOrigin(origin);
        }
        return client.connectAsync("ws://localhost:" + port + "/ws", handshake, stomp, new StompSessionHandlerAdapter() {
            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                errors.add(String.valueOf(headers.getFirst("message")));
            }
        });
    }

    @Test
    @SuppressWarnings("unchecked")
    void aSignedInPlayerPlaysAgainstTheBotOverTheConnection() throws Exception {
        given(introspector.introspect("good-token")).willReturn(new PlayerPrincipal(UUID.randomUUID(), "Huy"));
        session = connect("Bearer good-token", "http://localhost:5173").get(10, SECONDS);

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
        session.send("/app/solo/start", Map.of());

        Map<String, Object> started = views.poll(10, SECONDS);
        assertThat(started).containsEntry("turn", "BOT").containsEntry("chain", List.of());

        Map<String, Object> opened = views.poll(10, SECONDS);
        assertThat(opened).containsEntry("turn", "YOU");
        List<String> chain = (List<String>) opened.get("chain");
        assertThat(chain).hasSize(1);
        assertThat(opened.get("deadline")).isInstanceOf(String.class); // ISO-8601, e.g. "2026-12-03T10:00:15.9Z"

        String lastSyllable = dictionary.find(chain.getFirst()).orElseThrow().last();
        String answer = dictionary.wordsStartingWith(lastSyllable).stream()
                .filter(word -> !word.toString().equals(chain.getFirst())).findFirst().orElseThrow().toString();
        session.send("/app/solo/play", Map.of("text", answer));

        Map<String, Object> played = views.poll(10, SECONDS);
        assertThat(played).containsEntry("chain", List.of(chain.getFirst(), answer)).containsEntry("turn", "BOT");
        assertThat(played.get("rejection")).isNull();
    }

    @Test
    void connectingWithoutATokenIsRefusedWithTheReason() throws Exception {
        assertThatThrownBy(() -> connect(null, null).get(10, SECONDS)).isInstanceOf(ExecutionException.class);
        assertThat(errors.poll(10, SECONDS)).isEqualTo("Unauthorized - Missing bearer token");
    }

    @Test
    void connectingWithAnUnknownTokenIsRefusedWithTheReason() throws Exception {
        given(introspector.introspect("revoked")).willThrow(new BadOpaqueTokenException("Unknown or revoked token"));

        assertThatThrownBy(() -> connect("Bearer revoked", null).get(10, SECONDS)).isInstanceOf(ExecutionException.class);
        assertThat(errors.poll(10, SECONDS)).isEqualTo("Unauthorized - Unknown or revoked token");
    }

    @Test
    void aPageFromAnotherSiteCantOpenTheConnection() {
        given(introspector.introspect("good-token")).willReturn(new PlayerPrincipal(UUID.randomUUID(), "Huy"));

        assertThatThrownBy(() -> connect("Bearer good-token", "https://evil.example").get(10, SECONDS))
                .isInstanceOf(ExecutionException.class)
                .hasMessageContaining("[403]");
    }
}
