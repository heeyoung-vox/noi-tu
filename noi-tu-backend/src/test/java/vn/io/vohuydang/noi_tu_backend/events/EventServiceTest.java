package vn.io.vohuydang.noi_tu_backend.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.json.JsonMapper;

class EventServiceTest {

    private final EventRepository repository = mock(EventRepository.class);
    private final EventService service = new EventService(repository, JsonMapper.builder().build(),
            Clock.fixed(Instant.parse("2026-12-04T10:00:00Z"), ZoneOffset.UTC));
    private final UUID player = UUID.randomUUID();

    @ParameterizedTest
    @ValueSource(strings = {"share_clicked", "install_prompt_shown", "install_accepted"})
    void storesTheWhitelistedNames(String name) {
        service.recordFromClient(player, name, Map.of("where", "result"));

        ArgumentCaptor<Event> saved = ArgumentCaptor.forClass(Event.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getName()).isEqualTo(name);
        assertThat(saved.getValue().getPlayerId()).isEqualTo(player);
        assertThat(saved.getValue().getProps()).isEqualTo("{\"where\":\"result\"}");
    }

    @Test
    void propsAreOptional() {
        service.recordFromClient(player, "share_clicked", null);

        ArgumentCaptor<Event> saved = ArgumentCaptor.forClass(Event.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getProps()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"game_finished", "purchase", "", "SHARE_CLICKED"})
    void anyOtherNameIsA400AndNothingIsStored(String name) {
        assertThatThrownBy(() -> service.recordFromClient(player, name, null))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(repository, never()).save(any());
    }

    @Test
    void propsOverOneKilobyteAreRefused() {
        Map<String, Object> big = Map.of("blob", "x".repeat(1100));

        assertThatThrownBy(() -> service.recordFromClient(player, "share_clicked", big))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(repository, never()).save(any());
    }

    @Test
    void theServerMayRecordItsOwnEventNames() {
        service.record(player, "game_finished", Map.of("mode", "SOLO", "words", 4, "result", "WON"));

        ArgumentCaptor<Event> saved = ArgumentCaptor.forClass(Event.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getName()).isEqualTo("game_finished");
        assertThat(saved.getValue().getProps()).contains("\"mode\":\"SOLO\"").contains("\"words\":4");
    }
}
