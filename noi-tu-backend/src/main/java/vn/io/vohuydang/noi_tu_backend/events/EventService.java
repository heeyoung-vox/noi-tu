package vn.io.vohuydang.noi_tu_backend.events;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Our own analytics: a row per event in our database, nothing sent to anyone else. The page may only send the names
 * in {@link #CLIENT_EVENTS}, with small props, so a client can't fill the table with junk; the server records its own
 * events (game_started, game_finished) through {@link #record} without that restriction.
 */
@Service
public class EventService {

    /** What the page may report. Anything else is a 400. */
    static final Set<String> CLIENT_EVENTS = Set.of("share_clicked", "install_prompt_shown", "install_accepted");
    static final int MAX_PROPS_BYTES = 1024;

    private final EventRepository events;
    private final ObjectMapper json;
    private final Clock clock;

    EventService(EventRepository events, ObjectMapper json, Clock clock) {
        this.events = events;
        this.json = json;
        this.clock = clock;
    }

    /** From the page: validated first. */
    void recordFromClient(UUID player, String name, Map<String, Object> props) {
        if (name == null || !CLIENT_EVENTS.contains(name)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown event name");
        }
        String text = serialize(props);
        if (text != null && text.getBytes(StandardCharsets.UTF_8).length > MAX_PROPS_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "props is larger than " + MAX_PROPS_BYTES + " bytes");
        }
        events.save(new Event(player, name, text, clock.instant()));
    }

    /** From the server itself: trusted. */
    public void record(UUID player, String name, Map<String, ?> props) {
        events.save(new Event(player, name, serialize(props), clock.instant()));
    }

    private String serialize(Map<String, ?> props) {
        if (props == null || props.isEmpty()) {
            return null;
        }
        try {
            return json.writeValueAsString(props);
        } catch (JacksonException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "props is not valid JSON");
        }
    }
}
