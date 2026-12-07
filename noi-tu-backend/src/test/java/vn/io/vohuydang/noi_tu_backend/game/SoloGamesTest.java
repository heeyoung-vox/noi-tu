package vn.io.vohuydang.noi_tu_backend.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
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
import vn.io.vohuydang.noi_tu_backend.game.SoloView.Outcome;
import vn.io.vohuydang.noi_tu_backend.game.SoloView.Reason;
import vn.io.vohuydang.noi_tu_backend.game.SoloView.Turn;

class SoloGamesTest {

    /** The bot can only open with "hòa bình"; after "bình minh" it has nothing ("minh" starts no word). */
    private static final Dictionary DICTIONARY = new Dictionary(Stream.of("hòa bình", "bình minh")
            .map(w -> Word.of(w.split(" "))).toList());
    private static final Instant START = Instant.parse("2026-12-03T10:00:00Z");
    private static final String PLAYER = "player-1";

    private record Task(Runnable action, Instant at) {
    }

    private final GameRecorder recorder = mock(GameRecorder.class);
    private final List<Task> tasks = new ArrayList<>();
    private final Clock clock = mock(Clock.class);
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final SimpMessageSendingOperations messages = mock(SimpMessageSendingOperations.class);
    private final SoloGames solo = new SoloGames(DICTIONARY, new EasyBot(DICTIONARY, new Random(1)), new HardBot(DICTIONARY, new Random(1)), messages, scheduler, clock, recorder);

    @BeforeEach
    void recordScheduledTasks() {
        given(clock.instant()).willReturn(START);
        given(scheduler.schedule(any(Runnable.class), any(Instant.class))).willAnswer(call -> {
            tasks.add(new Task(call.getArgument(0), call.getArgument(1)));
            return null;
        });
    }

    /** Lets time pass until {@code seconds} after the start: runs every task due by then, each at its own time. */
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

    private SoloView lastView() {
        ArgumentCaptor<SoloView> views = ArgumentCaptor.forClass(SoloView.class);
        verify(messages, atLeastOnce()).convertAndSendToUser(eq(PLAYER), eq("/queue/solo"), views.capture());
        return views.getValue();
    }

    @Test
    void startingShowsTheBotThinkingThenItsOpeningWord() {
        solo.start(PLAYER, Difficulty.EASY);
        assertThat(lastView().chain()).isEmpty();
        assertThat(lastView().turn()).isEqualTo(Turn.BOT);

        advanceTo(0.9);
        assertThat(lastView().chain()).containsExactly("hòa bình");
        assertThat(lastView().turn()).isEqualTo(Turn.YOU);
        assertThat(lastView().deadline()).isEqualTo(START.plusMillis(900).plusSeconds(15));
        assertThat(lastView().serverTime()).isEqualTo(START.plusMillis(900));
    }

    @Test
    void aWordThatDoesntCountSaysWhyAndKeepsYourTurn() {
        solo.start(PLAYER, Difficulty.EASY);
        advanceTo(0.9);

        solo.play(PLAYER, "hòa bình");
        assertThat(lastView().rejection()).isEqualTo(new SoloView.Rejection("hòa bình", Reason.WRONG_START));
        assertThat(lastView().turn()).isEqualTo(Turn.YOU);

        solo.play(PLAYER, "xin chào bạn");
        assertThat(lastView().rejection().reason()).isEqualTo(Reason.NOT_IN_DICTIONARY);
    }

    @Test
    void whenTheBotHasNoWordLeftYouWin() {
        solo.start(PLAYER, Difficulty.EASY);
        advanceTo(0.9);

        advanceTo(3);
        solo.play(PLAYER, "bình minh");
        assertThat(lastView().turn()).isEqualTo(Turn.BOT);
        assertThat(lastView().rejection()).isNull();

        advanceTo(3.9);
        assertThat(lastView().outcome()).isEqualTo(Outcome.WON);
        assertThat(lastView().turn()).isNull();
    }

    @Test
    void whenYourTimeRunsOutYouLose() {
        solo.start(PLAYER, Difficulty.EASY);
        advanceTo(0.9);

        advanceTo(0.9 + 15.299);
        assertThat(lastView().outcome()).isNull();

        advanceTo(0.9 + 15.3);
        assertThat(lastView().outcome()).isEqualTo(Outcome.LOST);
    }

    @Test
    void aTimerFromAnEarlierTurnDoesNothing() {
        solo.start(PLAYER, Difficulty.EASY);
        advanceTo(0.9); // the bot opens; your timer is set for 0.9 + 15.3 = 16.2 s
        advanceTo(10);
        solo.play(PLAYER, "bình minh"); // in time: now it's the bot's turn, until 25 s

        Task yourOldTimer = tasks.stream().filter(t -> t.at().equals(START.plusMillis(16_200))).findFirst().orElseThrow();
        given(clock.instant()).willReturn(START.plusMillis(16_200));
        yourOldTimer.action().run();

        assertThat(lastView().outcome()).isNull();
        assertThat(lastView().turn()).isEqualTo(Turn.BOT);
    }

    @Test
    void startingAgainReplacesTheOldGameAndItsTimers() {
        solo.start(PLAYER, Difficulty.EASY);
        advanceTo(0.9);
        solo.start(PLAYER, Difficulty.EASY);

        advanceTo(60);
        // The first game's timers (15.3 s and 16.2 s) didn't touch the second one, which ended on its own (17.1 s).
        assertThat(lastView().chain()).containsExactly("hòa bình");
        assertThat(lastView().outcome()).isEqualTo(Outcome.LOST);
        assertThat(lastView().deadline()).isEqualTo(START.plusMillis(900 + 900).plusSeconds(15));
    }

    @Test
    void wordsBeforeAnyGameAreIgnored() {
        solo.play(PLAYER, "hòa bình");
        solo.resend(PLAYER);

        verify(messages, never()).convertAndSendToUser(any(), any(), any());
    }

    @Test
    void aDailyGameOpensWithTheGivenWordPlayedByTheBotAndIsMarkedDaily() {
        solo.startDaily(PLAYER, Word.of("hòa", "bình"), java.time.LocalDate.of(2026, 12, 4));

        SoloView view = lastView();
        assertThat(view.chain()).containsExactly("hòa bình");
        assertThat(view.turn()).isEqualTo(Turn.YOU);
        assertThat(view.daily()).isTrue();
        assertThat(view.deadline()).isEqualTo(START.plusSeconds(15));
    }

    @Test
    void anOrdinarySoloViewIsNotDaily() {
        solo.start(PLAYER, Difficulty.EASY);

        assertThat(lastView().daily()).isFalse();
    }

    @Test
    void aFinishedDailyGameIsRecordedOnceWithItsChainLength() {
        java.time.LocalDate date = java.time.LocalDate.of(2026, 12, 4);
        solo.startDaily(PLAYER, Word.of("hòa", "bình"), date);
        solo.play(PLAYER, "bình minh");
        advanceTo(5); // the bot has no word after "minh" and resigns
        solo.resend(PLAYER); // sending the finished view again must not record it again
        advanceTo(60);

        ArgumentCaptor<vn.io.vohuydang.noi_tu_backend.history.GameResult> result =
                ArgumentCaptor.forClass(vn.io.vohuydang.noi_tu_backend.history.GameResult.class);
        verify(recorder).finished(result.capture());
        assertThat(result.getValue().mode()).isEqualTo(vn.io.vohuydang.noi_tu_backend.history.GameMode.DAILY);
        assertThat(result.getValue().words()).isEqualTo(2);
        assertThat(result.getValue().humans()).containsExactly(PLAYER);
        assertThat(result.getValue().winner()).isEqualTo(PLAYER);
        assertThat(result.getValue().dailyDate()).isEqualTo(date);
        verify(recorder).started(vn.io.vohuydang.noi_tu_backend.history.GameMode.DAILY, List.of(PLAYER));
    }

    @Test
    void aSoloGameLostOnTimeIsRecordedWithNoWinner() {
        solo.start(PLAYER, Difficulty.EASY);
        advanceTo(60);

        ArgumentCaptor<vn.io.vohuydang.noi_tu_backend.history.GameResult> result =
                ArgumentCaptor.forClass(vn.io.vohuydang.noi_tu_backend.history.GameResult.class);
        verify(recorder).finished(result.capture());
        assertThat(result.getValue().mode()).isEqualTo(vn.io.vohuydang.noi_tu_backend.history.GameMode.SOLO);
        assertThat(result.getValue().winner()).isNull();
        assertThat(result.getValue().dailyDate()).isNull();
    }

    @Test
    void aGameReplacedBeforeItEndedIsNotRecorded() {
        solo.start(PLAYER, Difficulty.EASY);
        solo.start(PLAYER, Difficulty.EASY);

        verify(recorder, never()).finished(any());
    }

    private boolean resendSendsAView() {
        org.mockito.Mockito.clearInvocations(messages);
        solo.resend(PLAYER);
        try {
            verify(messages).convertAndSendToUser(eq(PLAYER), eq("/queue/solo"), any());
            return true;
        } catch (AssertionError e) {
            return false;
        }
    }

    @Test
    void aFinishedGameStaysReadableForTenMinutesThenIsForgotten() {
        solo.start(PLAYER, Difficulty.EASY);
        advanceTo(60); // lost on time at about 16 s

        assertThat(solo.hasActiveGame(PLAYER)).isFalse();
        advanceTo(16.2 + 599);
        assertThat(resendSendsAView()).isTrue();
        advanceTo(16.2 + 601);
        assertThat(resendSendsAView()).isFalse();
    }

    @Test
    void theCleanupOfAnOldGameDoesNotRemoveANewerOne() {
        solo.start(PLAYER, Difficulty.EASY);
        advanceTo(60); // first game finished, cleanup due at about 616 s
        advanceTo(500);
        solo.start(PLAYER, Difficulty.EASY);
        advanceTo(500.9);

        advanceTo(620); // the first game's cleanup ran; the second game (finished at about 517 s) is still kept
        assertThat(resendSendsAView()).isTrue();
    }

    @Test
    void hasActiveGameIsTrueOnlyWhileAGameIsBeingPlayed() {
        assertThat(solo.hasActiveGame(PLAYER)).isFalse();
        solo.start(PLAYER, Difficulty.EASY);
        assertThat(solo.hasActiveGame(PLAYER)).isTrue();
        advanceTo(60);
        assertThat(solo.hasActiveGame(PLAYER)).isFalse();
    }

    @Test
    void aPlayerAwayBeyondTheGraceLosesTheirGame() {
        solo.start(PLAYER, Difficulty.EASY);
        advanceTo(2);
        solo.markAway(PLAYER);

        advanceTo(21.9);
        assertThat(resendSendsAView()).isTrue();
        advanceTo(22);
        assertThat(resendSendsAView()).isFalse();
    }

    @Test
    void aPlayerWhoComesBackInTimeKeepsTheirGame() {
        solo.start(PLAYER, Difficulty.EASY);
        advanceTo(2);
        solo.markAway(PLAYER);
        advanceTo(10);
        solo.markPresent(PLAYER);

        advanceTo(30);
        assertThat(resendSendsAView()).isTrue();
    }
}
