package vn.io.vohuydang.noi_tu_backend.room;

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

import vn.io.vohuydang.noi_tu_backend.dictionary.Dictionary;
import vn.io.vohuydang.noi_tu_backend.player.PlayerPrincipal;
import vn.io.vohuydang.noi_tu_backend.player.PlayerTokenIntrospector;

/** Two real STOMP clients create, join, start and play one word in a room. Only the token lookup is replaced. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class RoomConnectionTest {

    @LocalServerPort
    private int port;

    @MockitoBean
    private PlayerTokenIntrospector introspector;

    @Autowired
    private Dictionary dictionary;

    private final WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
    private final List<StompSession> sessions = new java.util.ArrayList<>();

    RoomConnectionTest() {
        client.setMessageConverter(new JacksonJsonMessageConverter());
    }

    @AfterEach
    void disconnect() {
        sessions.stream().filter(StompSession::isConnected).forEach(StompSession::disconnect);
    }

    private record Player(String id, StompSession session, BlockingQueue<Map<String, Object>> views) {
    }

    @SuppressWarnings("unchecked")
    private Player connect(String token, String nickname) throws Exception {
        String id = UUID.randomUUID().toString();
        given(introspector.introspect(token)).willReturn(new PlayerPrincipal(UUID.fromString(id), nickname));
        StompHeaders stomp = new StompHeaders();
        stomp.add("Authorization", "Bearer " + token);
        WebSocketHttpHeaders handshake = new WebSocketHttpHeaders();
        handshake.setOrigin("http://localhost:5173");
        StompSession session = client.connectAsync("ws://localhost:" + port + "/ws", handshake, stomp,
                new StompSessionHandlerAdapter() { }).get(10, SECONDS);
        sessions.add(session);
        BlockingQueue<Map<String, Object>> views = new LinkedBlockingQueue<>();
        session.subscribe("/user/queue/room", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return Map.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                views.add((Map<String, Object>) payload);
            }
        });
        return new Player(id, session, views);
    }

    @Test
    @SuppressWarnings("unchecked")
    void twoPlayersCreateJoinStartAndPlayAWord() throws Exception {
        Player host = connect("room-token-1", "Huy");
        Player guest = connect("room-token-2", "Lan");

        host.session().send("/app/room/create", Map.of());
        Map<String, Object> created = host.views().poll(10, SECONDS);
        assertThat(created).containsEntry("status", "LOBBY");
        String code = (String) created.get("code");
        assertThat(code).hasSize(5);

        guest.session().send("/app/room/join", Map.of("code", code.toLowerCase()));
        Map<String, Object> joined = guest.views().poll(10, SECONDS);
        assertThat((List<Map<String, Object>>) joined.get("players")).extracting(p -> p.get("nickname")).containsExactly("Huy", "Lan");
        assertThat(host.views().poll(10, SECONDS).get("players")).asList().hasSize(2);

        host.session().send("/app/room/start", Map.of());
        Map<String, Object> started = host.views().poll(10, SECONDS);
        assertThat(started).containsEntry("status", "PLAYING");
        assertThat(guest.views().poll(10, SECONDS)).containsEntry("status", "PLAYING");
        String current = (String) started.get("currentPlayerId");
        assertThat(started.get("deadline")).isInstanceOf(String.class);

        Player mover = current.equals(host.id()) ? host : guest;
        String word = dictionary.words().getFirst().toString();
        mover.session().send("/app/room/play", Map.of("text", word));

        Map<String, Object> played = host.views().poll(10, SECONDS);
        assertThat(played).containsEntry("chain", List.of(word));
        assertThat(played.get("currentPlayerId")).isNotEqualTo(current);
        assertThat(guest.views().poll(10, SECONDS)).containsEntry("chain", List.of(word));
    }
}
