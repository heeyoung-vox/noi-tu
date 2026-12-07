package vn.io.vohuydang.noi_tu_backend.room;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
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
import vn.io.vohuydang.noi_tu_backend.game.SoloView.Reason;
import vn.io.vohuydang.noi_tu_backend.room.RoomView.Status;

class RoomsTest {

    private static final Dictionary DICTIONARY = new Dictionary(Stream.of("hòa bình", "bình minh", "minh mẫn")
            .map(w -> Word.of(w.split(" "))).toList());
    private static final Instant START = Instant.parse("2026-12-03T10:00:00Z");

    private record Task(Runnable action, Instant at) {
    }

    private final GameRecorder recorder = mock(GameRecorder.class);
    private final List<Task> tasks = new ArrayList<>();
    private final Clock clock = mock(Clock.class);
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final SimpMessageSendingOperations messages = mock(SimpMessageSendingOperations.class);
    private final Rooms rooms = new Rooms(DICTIONARY, messages, scheduler, clock, new Random(1), recorder);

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

    private RoomView view(String player) {
        ArgumentCaptor<RoomView> views = ArgumentCaptor.forClass(RoomView.class);
        verify(messages, atLeastOnce()).convertAndSendToUser(eq(player), eq("/queue/room"), views.capture());
        return views.getValue();
    }

    /** "a" creates a room; the others join it. Returns the code. */
    private String roomWith(String... players) {
        rooms.create(players[0], "nick-" + players[0]);
        String code = view(players[0]).code();
        for (int i = 1; i < players.length; i++) {
            rooms.join(players[i], "nick-" + players[i], code);
        }
        return code;
    }

    private List<String> turnOrder() {
        return view("a").players().stream().map(RoomView.Member::id).toList();
    }

    @Test
    void creatingMakesYouHostOfALobby() {
        rooms.create("a", "Huy");

        RoomView v = view("a");
        assertThat(v.code()).hasSize(5);
        assertThat(v.status()).isEqualTo(Status.LOBBY);
        assertThat(v.hostId()).isEqualTo("a");
        assertThat(v.players()).containsExactly(new RoomView.Member("a", "Huy", false, false));
        assertThat(v.currentPlayerId()).isNull();
        assertThat(v.winnerId()).isNull();
        assertThat(v.error()).isNull();
    }

    @Test
    void joiningByCodeShowsEveryoneTheNewPlayerList() {
        String code = roomWith("a");
        rooms.join("b", "Lan", "  " + code.toLowerCase() + " ");

        assertThat(view("b").players()).extracting(RoomView.Member::nickname).containsExactly("nick-a", "Lan");
        assertThat(view("a").players()).hasSize(2);
        assertThat(view("a").code()).isEqualTo(code);
    }

    @Test
    void anUnknownCodeFailsOnlyForTheAsker() {
        rooms.join("b", "Lan", "ZZZZZ");

        assertThat(view("b").error()).isEqualTo("ROOM_NOT_FOUND");
        assertThat(view("b").code()).isNull();
    }

    @Test
    void aSeventhPlayerIsTurnedAway() {
        String code = roomWith("a", "b", "c", "d", "e", "f");
        rooms.join("g", "G", code);

        assertThat(view("g").error()).isEqualTo("ROOM_FULL");
        assertThat(view("a").players()).hasSize(6);
    }

    @Test
    void youCantJoinARoomThatAlreadyStarted() {
        String code = roomWith("a", "b");
        rooms.start("a");
        rooms.join("c", "C", code);

        assertThat(view("c").error()).isEqualTo("ROOM_STARTED");
    }

    @Test
    void failingToJoinKeepsYouInYourOldRoom() {
        String code = roomWith("a");
        roomWith("b");
        rooms.join("b", "B", "ZZZZZ");
        rooms.join("a", "A", code); // already in it: just the view again

        assertThat(view("b").error()).isEqualTo("ROOM_NOT_FOUND");
        rooms.resend("b");
        assertThat(view("b").code()).isNotNull();
    }

    @Test
    void joiningAnotherRoomLeavesTheFirstOne() {
        String first = roomWith("a", "b");
        String second = roomWith("c");
        rooms.join("b", "B", second);

        assertThat(view("a").players()).extracting(RoomView.Member::id).containsExactly("a");
        assertThat(view("b").code()).isEqualTo(second);
        assertThat(view("c").players()).hasSize(2);
        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void whenTheHostLeavesTheLobbyTheNextPlayerBecomesHost() {
        roomWith("a", "b", "c");
        rooms.leave("a");

        assertThat(view("a").code()).isNull();
        assertThat(view("a").status()).isNull();
        assertThat(view("b").hostId()).isEqualTo("b");
        assertThat(view("c").players()).extracting(RoomView.Member::id).containsExactly("b", "c");
    }

    @Test
    void theRoomIsDeletedWhenTheLastPlayerLeaves() {
        String code = roomWith("a");
        rooms.leave("a");
        rooms.join("b", "B", code);

        assertThat(view("b").error()).isEqualTo("ROOM_NOT_FOUND");
    }

    @Test
    void onlyTheHostCanStart() {
        roomWith("a", "b");
        rooms.start("b");

        assertThat(view("b").error()).isEqualTo("NOT_HOST");
        assertThat(view("a").status()).isEqualTo(Status.LOBBY);
    }

    @Test
    void startingNeedsTwoPlayers() {
        roomWith("a");
        rooms.start("a");

        assertThat(view("a").error()).isEqualTo("NEED_MORE_PLAYERS");
    }

    @Test
    void wordsGoAroundInTurnOrderAndARejectedWordKeepsTheTurn() {
        roomWith("a", "b", "c");
        rooms.start("a");
        List<String> order = turnOrder();
        assertThat(order).containsExactlyInAnyOrder("a", "b", "c");
        assertThat(view("a").status()).isEqualTo(Status.PLAYING);
        assertThat(view("a").currentPlayerId()).isEqualTo(order.get(0));
        assertThat(view("b").deadline()).isEqualTo(START.plusSeconds(15));

        rooms.play(order.get(1), "hòa bình");
        assertThat(view(order.get(1)).rejection().reason()).isEqualTo(Reason.NOT_YOUR_TURN);
        assertThat(view(order.get(0)).rejection()).isNull();

        rooms.play(order.get(0), "xin chào bạn");
        assertThat(view(order.get(0)).rejection().reason()).isEqualTo(Reason.NOT_IN_DICTIONARY);
        assertThat(view(order.get(0)).currentPlayerId()).isEqualTo(order.get(0));
        assertThat(view(order.get(2)).rejection()).isNull();

        rooms.play(order.get(0), "hòa bình");
        assertThat(view(order.get(2)).chain()).containsExactly("hòa bình");
        assertThat(view(order.get(2)).currentPlayerId()).isEqualTo(order.get(1));
        assertThat(view(order.get(0)).rejection()).isNull();

        rooms.play(order.get(1), "bình minh");
        assertThat(view("a").currentPlayerId()).isEqualTo(order.get(2));
    }

    @Test
    void aTimeoutKnocksOutOnePlayerAndTheLastOneStandingWins() {
        roomWith("a", "b", "c");
        rooms.start("a");
        List<String> order = turnOrder();

        advanceTo(15.299);
        assertThat(view("a").currentPlayerId()).isEqualTo(order.get(0));

        advanceTo(15.3);
        assertThat(view("a").players().get(0).out()).isTrue();
        assertThat(view("a").currentPlayerId()).isEqualTo(order.get(1));
        assertThat(view("a").status()).isEqualTo(Status.PLAYING);

        advanceTo(30.6);
        assertThat(view("a").status()).isEqualTo(Status.FINISHED);
        assertThat(view("a").winnerId()).isEqualTo(order.get(2));
        assertThat(view("a").currentPlayerId()).isNull();
        assertThat(view("a").deadline()).isNull();
    }

    @Test
    void leavingMidGameResignsButStaysListedAsOut() {
        roomWith("a", "b", "c");
        rooms.start("a");
        List<String> order = turnOrder();
        String current = order.get(0);

        rooms.leave(current);

        String other = order.get(1).equals(current) ? order.get(2) : order.get(1);
        assertThat(view(current).code()).isNull();
        RoomView v = view(other);
        assertThat(v.status()).isEqualTo(Status.PLAYING);
        assertThat(v.players()).hasSize(3);
        assertThat(v.players().get(0)).isEqualTo(new RoomView.Member(current, "nick-" + current, true, false));
        assertThat(v.currentPlayerId()).isEqualTo(order.get(1));
    }

    @Test
    void whenAllButOneLeaveTheGameFinishesWithThemAsWinner() {
        roomWith("a", "b");
        rooms.start("a");
        rooms.leave("b");

        assertThat(view("a").status()).isEqualTo(Status.FINISHED);
        assertThat(view("a").winnerId()).isEqualTo("a");
    }

    @Test
    void theHostCanStartARematchWithTheSameMembers() {
        roomWith("a", "b");
        rooms.start("a");
        advanceTo(15.3);
        assertThat(view("a").status()).isEqualTo(Status.FINISHED);

        rooms.start("b");
        assertThat(view("b").error()).isEqualTo("NOT_HOST");

        rooms.start("a");
        RoomView v = view("a");
        assertThat(v.status()).isEqualTo(Status.PLAYING);
        assertThat(v.chain()).isEmpty();
        assertThat(v.winnerId()).isNull();
        assertThat(v.players()).extracting(RoomView.Member::out).containsOnly(false);
        assertThat(v.deadline()).isEqualTo(START.plusMillis(15_300).plusSeconds(15));
    }

    @Test
    void startingWhileAlreadyPlayingIsRefused() {
        roomWith("a", "b");
        rooms.start("a");
        rooms.start("a");

        assertThat(view("a").error()).isEqualTo("ROOM_STARTED");
    }

    @Test
    void aTimerFromBeforeTheRematchDoesNothing() {
        roomWith("a", "b");
        rooms.start("a");
        List<String> order = turnOrder();
        advanceTo(1);
        rooms.play(order.get(0), "hòa bình"); // timers: first player's old one (15.3 s), second player's (16.3 s)
        Task old = tasks.stream().filter(t -> t.at().equals(START.plusMillis(15_300))).findFirst().orElseThrow();
        Task second = tasks.stream().filter(t -> t.at().equals(START.plusMillis(16_300))).findFirst().orElseThrow();

        tasks.remove(second);
        given(clock.instant()).willReturn(START.plusMillis(16_300));
        second.action().run();
        assertThat(view("a").status()).isEqualTo(Status.FINISHED);

        rooms.start("a"); // rematch at 16.3 s: new game, deadline 31.3 s
        tasks.remove(old);
        given(clock.instant()).willReturn(START.plusMillis(31_600));
        old.action().run();

        assertThat(view("a").status()).isEqualTo(Status.PLAYING);
        assertThat(view("a").players()).extracting(RoomView.Member::out).containsOnly(false);
    }

    @Test
    void askingForTheStateOutsideAnyRoomSaysSo() {
        rooms.resend("z");

        assertThat(view("z").code()).isNull();
        assertThat(view("z").status()).isNull();
        assertThat(view("z").error()).isNull();
    }

    private RoomView.Member member(RoomView v, String id) {
        return v.players().stream().filter(m -> m.id().equals(id)).findFirst().orElseThrow();
    }

    @Test
    void awayThenBackWithinTheGraceKeepsThePlayer() {
        roomWith("a", "b");
        long before = view("a").seq();

        rooms.markAway("b");
        assertThat(member(view("a"), "b").away()).isTrue();
        long whileAway = view("a").seq();
        assertThat(whileAway).isGreaterThan(before);

        advanceTo(10);
        rooms.markPresent("b");
        assertThat(member(view("a"), "b").away()).isFalse();
        assertThat(view("a").seq()).isGreaterThan(whileAway);

        advanceTo(30); // the old grace timer fires at 20 s and must do nothing
        assertThat(view("a").players()).hasSize(2);
        assertThat(rooms.isInRoom("b")).isTrue();
    }

    @Test
    void awayBeyondTheGraceLeavesTheRoom() {
        roomWith("a", "b");

        rooms.markAway("b");
        advanceTo(19);
        assertThat(view("a").players()).hasSize(2);
        advanceTo(21);

        assertThat(view("a").players()).extracting(RoomView.Member::id).containsExactly("a");
        assertThat(rooms.isInRoom("b")).isFalse();
    }

    @Test
    void awayTwiceDoesNotRestartTheClockAndBackThenAwayAgainGetsAFreshGrace() {
        roomWith("a", "b");
        rooms.markAway("b");
        advanceTo(10);
        rooms.markPresent("b");
        rooms.markAway("b"); // fresh grace until 30 s; the first timer (20 s) is stale
        advanceTo(25);
        assertThat(rooms.isInRoom("b")).isTrue();
        advanceTo(31);
        assertThat(rooms.isInRoom("b")).isFalse();
    }

    @Test
    void anAwayPlayerInAGameStillTimesOutLikeAnyoneElse() {
        roomWith("a", "b", "c");
        rooms.start("a");
        String first = turnOrder().get(0);

        rooms.markAway(first);
        advanceTo(16);

        assertThat(member(view("a"), first).out()).isTrue();
        assertThat(view("a").status()).isEqualTo(Status.PLAYING);
    }

    @Test
    void whenTheHostLeavesTheNextPresentPlayerBecomesHostInEveryStatus() {
        roomWith("a", "b", "c");
        rooms.markAway("b");
        rooms.leave("a");
        assertThat(view("c").hostId()).isEqualTo("c");

        rooms.leave("c"); // only the away player is left: they become host rather than the room closing
        assertThat(view("b").hostId()).isEqualTo("b");

        roomWith("d", "e", "f");
        rooms.start("d");
        rooms.leave("d");
        assertThat(view("e").hostId()).isEqualTo("e");
        assertThat(view("e").status()).isEqualTo(Status.PLAYING);
    }

    @Test
    void whenTheHostLeavesAFinishedRoomTheHostPasses() {
        roomWith("a", "b", "c");
        rooms.start("a");
        rooms.leave("b");
        rooms.leave("c");
        assertThat(view("a").status()).isEqualTo(Status.FINISHED);

        rooms.leave("a");
        assertThat(rooms.isInRoom("a")).isFalse();
    }

    @Test
    void aTwoPlayerGameEndsAtOnceWhenOneLeaves() {
        roomWith("a", "b");
        rooms.start("a");

        rooms.leave("b");

        assertThat(view("a").status()).isEqualTo(Status.FINISHED);
        assertThat(view("a").winnerId()).isEqualTo("a");
    }

    @Test
    void aRoomWhoseMembersAllVanishIsDeletedByTheGraceTimers() {
        String code = roomWith("a", "b");

        rooms.markAway("a");
        rooms.markAway("b");
        advanceTo(21);

        assertThat(rooms.isInRoom("a")).isFalse();
        assertThat(rooms.isInRoom("b")).isFalse();
        rooms.join("z", "Z", code);
        assertThat(view("z").error()).isEqualTo("ROOM_NOT_FOUND");
    }

    @Test
    void createStartedOpensAPlayingRoomWithTheFirstPlayerAsHost() {
        rooms.createStarted(List.of(new Rooms.Entrant("a", "Huy"), new Rooms.Entrant("b", "Lan")));

        RoomView v = view("b");
        assertThat(v.status()).isEqualTo(Status.PLAYING);
        assertThat(v.hostId()).isEqualTo("a");
        assertThat(v.players()).extracting(RoomView.Member::id).containsExactlyInAnyOrder("a", "b");
        assertThat(view("a").code()).isEqualTo(v.code());
    }

    @Test
    void aFinishedRoomGameIsRecordedOnceAsARoomGameIncludingWhoLeft() {
        roomWith("a", "b");
        rooms.start("a");
        List<String> order = turnOrder();
        rooms.leave(order.get(0));
        rooms.leave(order.get(0)); // a second finish path for the same game
        advanceTo(60);

        org.mockito.ArgumentCaptor<vn.io.vohuydang.noi_tu_backend.history.GameResult> result =
                org.mockito.ArgumentCaptor.forClass(vn.io.vohuydang.noi_tu_backend.history.GameResult.class);
        verify(recorder).finished(result.capture());
        assertThat(result.getValue().mode()).isEqualTo(vn.io.vohuydang.noi_tu_backend.history.GameMode.ROOM);
        assertThat(result.getValue().humans()).containsExactlyInAnyOrder("a", "b");
        assertThat(result.getValue().winner()).isEqualTo(order.get(1));
        verify(recorder).started(vn.io.vohuydang.noi_tu_backend.history.GameMode.ROOM, order);
    }

    @Test
    void aQuickMatchRoomRecordsItsGameAsQuick() {
        rooms.createStarted(List.of(new Rooms.Entrant("a", "A"), new Rooms.Entrant("b", "B")));
        advanceTo(200); // everyone times out in turn; the game ends

        org.mockito.ArgumentCaptor<vn.io.vohuydang.noi_tu_backend.history.GameResult> result =
                org.mockito.ArgumentCaptor.forClass(vn.io.vohuydang.noi_tu_backend.history.GameResult.class);
        verify(recorder).finished(result.capture());
        assertThat(result.getValue().mode()).isEqualTo(vn.io.vohuydang.noi_tu_backend.history.GameMode.QUICK);
    }

    @Test
    void aFinishedRoomNobodyLeavesIsDeletedThirtyMinutesLater() {
        String code = roomWith("a", "b");
        rooms.start("a");
        rooms.leave("b"); // resigns: the game ends, a wins
        assertThat(view("a").status()).isEqualTo(Status.FINISHED);

        advanceTo(1799);
        assertThat(rooms.isInRoom("a")).isTrue();
        advanceTo(1800);

        assertThat(rooms.isInRoom("a")).isFalse();
        assertThat(view("a").code()).isNull();
        assertThat(view("a").seq()).isZero();
        rooms.join("z", "Z", code);
        assertThat(view("z").error()).isEqualTo("ROOM_NOT_FOUND");
    }

    @Test
    void aRematchCancelsTheFinishedRoomCleanup() {
        roomWith("a", "b");
        rooms.start("a");
        advanceTo(16); // someone timed out, the other won: FINISHED, cleanup due at about 1815 s
        assertThat(view("a").status()).isEqualTo(Status.FINISHED);
        advanceTo(600);
        rooms.start("a"); // rematch; it also ends by timeout at about 616 s, so a new cleanup is due at about 2416 s

        advanceTo(1900);
        assertThat(rooms.isInRoom("a")).isTrue();
        advanceTo(2500);
        assertThat(rooms.isInRoom("a")).isFalse();
    }

    @Test
    void anIdleLobbyWhoseMembersAreAllAwayDisappears() {
        String code = roomWith("a", "b", "c");

        rooms.markAway("a");
        rooms.markAway("b");
        rooms.markAway("c");
        advanceTo(21);

        assertThat(rooms.isInRoom("a")).isFalse();
        rooms.join("z", "Z", code);
        assertThat(view("z").error()).isEqualTo("ROOM_NOT_FOUND");
    }
}
