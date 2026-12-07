package vn.io.vohuydang.noi_tu_backend.history;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import vn.io.vohuydang.noi_tu_backend.events.EventService;

/**
 * What the game code calls when a game starts or finishes. It only queues the work: the database write runs on its own
 * thread, so a game (which holds its lock while calling this) never waits for the database. Nothing here may break a
 * game: every failure, including a full queue, is logged and swallowed. The cost is that a crash can lose the last
 * few records; that is fine for history and statistics.
 */
@Service
public class GameRecorder {

    private static final Logger log = LoggerFactory.getLogger(GameRecorder.class);

    private final GameHistory history;
    private final EventService events;
    private final Executor executor;

    GameRecorder(GameHistory history, EventService events, @Qualifier("recorderExecutor") Executor executor) {
        this.history = history;
        this.events = events;
        this.executor = executor;
    }

    /** A game began. {@code humans} are the people playing (not the bot). */
    public void started(GameMode mode, List<String> humans) {
        submit("game_started", () -> {
            for (String human : humans) {
                events.record(toUuid(human), "game_started", Map.of("mode", mode.name()));
            }
        });
    }

    /** A game ended. Safe to call more than once for the same game: it is stored once. */
    public void finished(GameResult result) {
        submit("game history " + result.id(), () -> history.save(result));
        submit("game_finished", () -> {
            for (String human : result.humans()) {
                events.record(toUuid(human), "game_finished", Map.of("mode", result.mode().name(),
                        "words", result.words(), "result", result.won(human) ? "WON" : "LOST"));
            }
        });
    }

    private void submit(String what, Runnable task) {
        try {
            executor.execute(() -> {
                try {
                    task.run();
                } catch (RuntimeException e) {
                    log.warn("Could not record {}", what, e);
                }
            });
        } catch (RuntimeException e) {
            log.warn("Could not queue {}", what, e);
        }
    }

    private static UUID toUuid(String id) {
        return UUID.fromString(id);
    }
}
