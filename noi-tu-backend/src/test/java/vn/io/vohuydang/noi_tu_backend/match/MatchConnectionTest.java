package vn.io.vohuydang.noi_tu_backend.match;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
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

/** Two real STOMP clients join the quick-match queue and both end up in a started room. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class MatchConnectionTest {

    @LocalServerPort
    private int port;

    @MockitoBean
    private PlayerTokenIntrospector introspector;

    private final WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
    private final List<StompSession> sessions = new ArrayList<>();

    MatchConnectionTest() {
        client.setMessageConverter(new JacksonJsonMessageConverter());
    }

    @AfterEach
    void disconnect() {
        sessions.stream().filter(StompSession::isConnected).forEach(StompSession::disconnect);
    }

    private record Player(StompSession session, BlockingQueue<Map<String, Object>> match,
            BlockingQueue<Map<String, Object>> room) {
    }

    private BlockingQueue<Map<String, Object>> subscribe(StompSession session, String destination) {
        BlockingQueue<Map<String, Object>> received = new LinkedBlockingQueue<>();
        session.subscribe(destination, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return Map.class;
            }

            @Override
            @SuppressWarnings("unchecked")
            public void handleFrame(StompHeaders headers, Object payload) {
                received.add((Map<String, Object>) payload);
            }
        });
        return received;
    }

    private Player connect(String token, String nickname) throws Exception {
        given(introspector.introspect(token)).willReturn(new PlayerPrincipal(UUID.randomUUID(), nickname));
        StompHeaders stomp = new StompHeaders();
        stomp.add("Authorization", "Bearer " + token);
        WebSocketHttpHeaders handshake = new WebSocketHttpHeaders();
        handshake.setOrigin("http://localhost:5173");
        StompSession session = client.connectAsync("ws://localhost:" + port + "/ws", handshake, stomp,
                new StompSessionHandlerAdapter() { }).get(10, SECONDS);
        sessions.add(session);
        return new Player(session, subscribe(session, "/user/queue/match"), subscribe(session, "/user/queue/room"));
    }

    @Test
    void twoPlayersJoiningAreMatchedIntoAPlayingRoom() throws Exception {
        Player first = connect("match-token-1", "Huy");
        Player second = connect("match-token-2", "Lan");

        first.session().send("/app/match/join", new byte[0]);
        assertThat(first.match().poll(10, SECONDS)).containsEntry("status", "SEARCHING");
        second.session().send("/app/match/join", new byte[0]);

        assertThat(first.match().poll(10, SECONDS)).containsEntry("status", "MATCHED_ROOM");
        assertThat(second.match().poll(10, SECONDS)).containsEntry("status", "MATCHED_ROOM");
        Map<String, Object> firstView = first.room().poll(10, SECONDS);
        assertThat(firstView).containsEntry("status", "PLAYING");
        assertThat(firstView.get("seq")).isNotNull();
        assertThat(second.room().poll(10, SECONDS)).containsEntry("status", "PLAYING");
    }
}
