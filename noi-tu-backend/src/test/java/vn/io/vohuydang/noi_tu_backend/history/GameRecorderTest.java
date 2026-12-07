package vn.io.vohuydang.noi_tu_backend.history;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import org.junit.jupiter.api.Test;

import vn.io.vohuydang.noi_tu_backend.events.EventService;

class GameRecorderTest {

    private final GameHistory history = mock(GameHistory.class);
    private final EventService events = mock(EventService.class);
    private final UUID player = UUID.randomUUID();
    private final GameResult result = new GameResult(UUID.randomUUID().toString(), GameMode.SOLO,
            Instant.parse("2026-12-04T10:00:00Z"), Instant.parse("2026-12-04T10:01:00Z"), 5, List.of(player.toString()),
            player.toString(), null);

    @Test
    void savesTheGameAndRecordsAFinishedEvent() {
        new GameRecorder(history, events, Runnable::run).finished(result);

        verify(history).save(result);
        verify(events).record(player, "game_finished", Map.of("mode", "SOLO", "words", 5, "result", "WON"));
    }

    @Test
    void recordsAStartedEvent() {
        new GameRecorder(history, events, Runnable::run).started(GameMode.ROOM, List.of(player.toString()));

        verify(events).record(player, "game_started", Map.of("mode", "ROOM"));
    }

    @Test
    void aDatabaseFailureNeverReachesTheGame() {
        willThrow(new IllegalStateException("db down")).given(history).save(any());
        willThrow(new IllegalStateException("db down")).given(events).record(any(), any(), any());
        GameRecorder recorder = new GameRecorder(history, events, Runnable::run);

        assertThatCode(() -> recorder.finished(result)).doesNotThrowAnyException();
        assertThatCode(() -> recorder.started(GameMode.SOLO, List.of(player.toString()))).doesNotThrowAnyException();
    }

    @Test
    void aFullQueueNeverReachesTheGameEither() {
        Executor full = task -> {
            throw new RejectedExecutionException("queue full");
        };
        GameRecorder recorder = new GameRecorder(history, events, full);

        assertThatCode(() -> recorder.finished(result)).doesNotThrowAnyException();
        assertThatCode(() -> recorder.started(GameMode.SOLO, List.of("x"))).doesNotThrowAnyException();
    }

    @Test
    void theWorkRunsOnTheExecutorNotOnTheCallingThread() {
        Executor[] captured = new Executor[1];
        Runnable[] queued = new Runnable[2];
        int[] count = {0};
        captured[0] = task -> queued[count[0]++] = task;
        new GameRecorder(history, events, captured[0]).finished(result);

        verify(history, org.mockito.Mockito.never()).save(any());
        queued[0].run();
        verify(history).save(eq(result));
    }
}
