package vn.io.vohuydang.noi_tu_backend.match;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.scheduling.TaskScheduler;

import vn.io.vohuydang.noi_tu_backend.history.GameRecorder;
import vn.io.vohuydang.noi_tu_backend.dictionary.Dictionary;
import vn.io.vohuydang.noi_tu_backend.dictionary.Word;
import vn.io.vohuydang.noi_tu_backend.game.Difficulty;
import vn.io.vohuydang.noi_tu_backend.game.SoloGames;
import vn.io.vohuydang.noi_tu_backend.room.RoomView;
import vn.io.vohuydang.noi_tu_backend.room.Rooms;

class MatchQueueTest {

    private static final Dictionary DICTIONARY = new Dictionary(Stream.of("hòa bình", "bình minh")
            .map(w -> Word.of(w.split(" "))).toList());
    private static final Instant START = Instant.parse("2026-12-04T10:00:00Z");

    private record Task(Runnable action, Instant at) {
    }

    private final List<Task> tasks = new ArrayList<>();
    private final Clock clock = mock(Clock.class);
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final SimpMessageSendingOperations messages = mock(SimpMessageSendingOperations.class);
    private final SoloGames solo = mock(SoloGames.class);
    private final Rooms rooms = new Rooms(DICTIONARY, messages, scheduler, clock, new Random(1), mock(GameRecorder.class));
    private final MatchQueue queue = new MatchQueue(rooms, solo, messages, scheduler, clock);

    @BeforeEach
    void recordScheduledTasks() {
        given(clock.instant()).willReturn(START);
        given(scheduler.schedule(any(Runnable.class), any(Instant.class))).willAnswer(call -> {
            tasks.add(new Task(call.getArgument(0), call.getArgument(1)));
            return null;
        });
    }

    private void advanceTo(double seconds) {
        Instant end = START.plusMillis((long) (seconds * 1000));
        while (true) {
            Task next = tasks.stream().filter(t -> !t.at().isAfter(end)).min((a, b) -> a.at().compareTo(b.at())).orElse(null);
            if (next == null) {
                break;
            }
            tasks.remove(next);
            given(clock.instant()).willReturn(next.at());
            next.action().run();
        }
        given(clock.instant()).willReturn(end);
    }

    private List<String> statuses(String player) {
        ArgumentCaptor<MatchView> views = ArgumentCaptor.forClass(MatchView.class);
        verify(messages, atLeastOnce()).convertAndSendToUser(eq(player), eq("/queue/match"), views.capture());
        return views.getAllValues().stream().map(MatchView::status).toList();
    }

    private RoomView roomView(String player) {
        ArgumentCaptor<RoomView> views = ArgumentCaptor.forClass(RoomView.class);
        verify(messages, atLeastOnce()).convertAndSendToUser(eq(player), eq("/queue/room"), views.capture());
        return views.getValue();
    }

    @Test
    void joiningAnEmptyQueueSearches() {
        queue.join("a", "Huy");

        assertThat(statuses("a")).containsExactly("SEARCHING");
    }

    @Test
    void twoPlayersArePairedAtOnceIntoAStartedRoom() {
        queue.join("a", "Huy");
        queue.join("b", "Lan");

        assertThat(statuses("a")).containsExactly("SEARCHING", "MATCHED_ROOM");
        assertThat(statuses("b")).containsExactly("MATCHED_ROOM");
        RoomView v = roomView("b");
        assertThat(v.status()).isEqualTo(RoomView.Status.PLAYING);
        assertThat(v.hostId()).isEqualTo("a");
        assertThat(v.players()).hasSize(2);
        assertThat(roomView("a").code()).isEqualTo(v.code());
    }

    @Test
    void nobodyComingMeansABotGameAfterTenSeconds() {
        queue.join("a", "Huy");

        advanceTo(9);
        verify(solo, never()).start(any(), any());
        advanceTo(11);

        verify(solo).start("a", Difficulty.EASY);
        assertThat(statuses("a")).containsExactly("SEARCHING", "MATCHED_BOT");
    }

    @Test
    void cancelLeavesTheQueueAndTheBackfillDoesNothing() {
        queue.join("a", "Huy");
        queue.cancel("a");
        advanceTo(11);

        assertThat(statuses("a")).containsExactly("SEARCHING", "IDLE");
        verify(solo, never()).start(any(), any());
        queue.join("b", "Lan"); // a is gone, so b waits instead of being paired
        assertThat(statuses("b")).containsExactly("SEARCHING");
    }

    @Test
    void joiningTwiceOrWhileInARoomIsIgnored() {
        queue.join("a", "Huy");
        queue.join("a", "Huy");
        assertThat(statuses("a")).containsExactly("SEARCHING", "SEARCHING");

        queue.join("b", "Lan"); // paired; both now in a room
        queue.join("a", "Huy");
        queue.join("c", "Nam");
        assertThat(statuses("a")).containsExactly("SEARCHING", "SEARCHING", "MATCHED_ROOM", "MATCHED_ROOM");
        assertThat(statuses("c")).containsExactly("SEARCHING"); // a was not queued again, so c waits alone
    }

    @Test
    void aStaleBackfillTimerAfterAPairingDoesNothing() {
        queue.join("a", "Huy");
        queue.join("b", "Lan");
        advanceTo(11);

        verify(solo, never()).start(any(), any());
        assertThat(statuses("a")).containsExactly("SEARCHING", "MATCHED_ROOM");
    }

    @Test
    void aStaleBackfillTimerFromAnEarlierStayDoesNotHitTheNewStay() {
        queue.join("a", "Huy");
        advanceTo(5);
        queue.cancel("a");
        queue.join("a", "Huy"); // new stay from 5 s: backfill at 15 s; the old timer at 10 s is stale
        advanceTo(12);
        verify(solo, never()).start(any(), any());
        advanceTo(16);
        verify(solo, times(1)).start("a", Difficulty.EASY);
    }

    @Test
    void anAwayPlayerWhoDoesNotReturnLeavesTheQueueAndIsNotPaired() {
        queue.join("a", "Huy");
        queue.markAway("a");
        queue.join("b", "Lan"); // a is away: b must not be paired with them
        assertThat(statuses("b")).containsExactly("SEARCHING");

        advanceTo(21);
        queue.resend("a");
        assertThat(statuses("a")).containsExactly("SEARCHING", "IDLE");
        verify(solo, never()).start(eq("a"), any());
    }

    @Test
    void anAwayPlayerWhoReturnsAfterTheBackfillTimeGetsTheBotGame() {
        queue.join("a", "Huy");
        advanceTo(2);
        queue.markAway("a");
        advanceTo(12); // backfill skipped while away
        verify(solo, never()).start(any(), any());

        queue.markPresent("a");

        verify(solo).start("a", Difficulty.EASY);
    }

    @Test
    void aPlayerInAnUnfinishedSoloGameIsReportedAsMatchedBot() {
        given(solo.hasActiveGame("a")).willReturn(true);

        queue.resend("a");

        assertThat(statuses("a")).containsExactly("MATCHED_BOT");
    }
}
