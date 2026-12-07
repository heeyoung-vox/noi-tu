package vn.io.vohuydang.noi_tu_backend.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import vn.io.vohuydang.noi_tu_backend.dictionary.Dictionary;
import vn.io.vohuydang.noi_tu_backend.dictionary.Word;
import vn.io.vohuydang.noi_tu_backend.game.PlayResult.Accepted;
import vn.io.vohuydang.noi_tu_backend.game.PlayResult.Reason;
import vn.io.vohuydang.noi_tu_backend.game.PlayResult.Rejected;

class GameTest {

    static final Dictionary DICTIONARY = new Dictionary(Stream.of(
            "học sinh", "sinh viên", "viên chức", "chức năng", "năng lực",
            "hòa bình", "bình minh", "minh mẫn", "bình an", "an bình", "an toàn")
            .map(w -> Word.of(w.split(" "))).toList());

    static final Instant START = Instant.parse("2026-12-03T10:00:00Z");
    static final GameRules RULES = new GameRules(Duration.ofSeconds(15), Duration.ofMillis(300));

    private final Game game = new Game(DICTIONARY, RULES, List.of("an", "binh"), START);

    private static Instant at(double seconds) {
        return START.plusMillis((long) (seconds * 1000));
    }

    @Test
    void needsAtLeastTwoDifferentPlayers() {
        assertThatThrownBy(() -> new Game(DICTIONARY, RULES, List.of("an"), START)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Game(DICTIONARY, RULES, List.of("an", "an"), START)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theFirstPlayerStartsWithTheFullTurnTime() {
        assertThat(game.currentPlayer()).isEqualTo("an");
        assertThat(game.deadline()).isEqualTo(at(15));
        assertThat(game.lastWord()).isEmpty();
    }

    @Nested
    class TheChainRule {

        @Test
        void theFirstWordCanBeAnyWord() {
            assertThat(game.play("an", "học sinh", at(1)))
                    .isEqualTo(new Accepted(Word.of("học", "sinh"), "binh", at(16)));
        }

        @Test
        void theNextWordMustStartWithTheLastSyllable() {
            game.play("an", "học sinh", at(1));

            assertThat(game.play("binh", "hòa bình", at(2))).isEqualTo(new Rejected(Reason.WRONG_START));
            assertThat(game.play("binh", "sinh viên", at(3))).isInstanceOf(Accepted.class);
            assertThat(game.chain()).extracting(Word::toString).containsExactly("học sinh", "sinh viên");
        }

        @Test
        void spellingDifferencesStillChain() {
            game.play("an", "hoà bình", at(1));

            assertThat(game.play("binh", "  BÌNH   minh ", at(2))).isInstanceOf(Accepted.class);
        }
    }

    @Nested
    class WhatCounts {

        @Test
        void aWordNotInTheDictionaryIsRejected() {
            assertThat(game.play("an", "xyz abc", at(1))).isEqualTo(new Rejected(Reason.NOT_IN_DICTIONARY));
        }

        @Test
        void aWordCanBePlayedOnlyOnceEvenWithAnotherSpelling() {
            game.play("an", "bình an", at(1));
            game.play("binh", "an bình", at(2));

            assertThat(game.play("an", "BÌNH  an", at(3))).isEqualTo(new Rejected(Reason.ALREADY_PLAYED));
            assertThat(game.play("an", "bình minh", at(4))).isInstanceOf(Accepted.class);
        }

        @Test
        void aRejectedWordKeepsTheTurnAndTheClock() {
            game.play("an", "xyz abc", at(5));

            assertThat(game.currentPlayer()).isEqualTo("an");
            assertThat(game.deadline()).isEqualTo(at(15));
            assertThat(game.chain()).isEmpty();
        }

        @Test
        void onlyThePlayerWhoseTurnItIsCanPlay() {
            assertThat(game.play("binh", "học sinh", at(1))).isInstanceOf(PlayResult.NotYourTurn.class);
        }
    }

    @Nested
    class Time {

        @Test
        void anAcceptedWordPassesTheTurnAndRestartsTheClock() {
            game.play("an", "học sinh", at(4));

            assertThat(game.currentPlayer()).isEqualTo("binh");
            assertThat(game.deadline()).isEqualTo(at(19));
        }

        @Test
        void aWordArrivingWithinTheGraceAfterTheDeadlineStillCounts() {
            assertThat(game.play("an", "học sinh", at(15.299))).isInstanceOf(Accepted.class);
        }

        @Test
        void aWordArrivingAfterTheGraceIsTooLate() {
            assertThat(game.play("an", "học sinh", at(15.3))).isInstanceOf(PlayResult.TooLate.class);
            assertThat(game.chain()).isEmpty();
        }

        @Test
        void theTimerDoesNothingBeforeTheDeadlinePlusGrace() {
            assertThat(game.timeOut(at(15.299))).isEmpty();
            assertThat(game.isFinished()).isFalse();
        }

        @Test
        void runningOutOfTimeLosesTheGame() {
            assertThat(game.timeOut(at(15.3))).contains("an");

            assertThat(game.isFinished()).isTrue();
            assertThat(game.winner()).contains("binh");
            assertThat(game.play("binh", "học sinh", at(16))).isInstanceOf(PlayResult.GameOver.class);
            assertThat(game.timeOut(at(99))).isEmpty();
        }
    }

    @Nested
    class MoreThanTwoPlayers {

        private final Game three = new Game(DICTIONARY, RULES, List.of("an", "binh", "chi"), START);

        @Test
        void aPlayerWhoIsOutIsSkippedAndTheLastOneInWins() {
            three.play("an", "học sinh", at(1));
            assertThat(three.timeOut(at(16.3))).contains("binh");

            assertThat(three.isFinished()).isFalse();
            assertThat(three.currentPlayer()).isEqualTo("chi");
            assertThat(three.deadline()).isEqualTo(at(31.3));

            three.play("chi", "sinh viên", at(20));
            assertThat(three.currentPlayer()).isEqualTo("an");
            three.play("an", "viên chức", at(21));
            assertThat(three.currentPlayer()).isEqualTo("chi");

            three.resign("an", at(22));
            assertThat(three.winner()).contains("chi");
        }

        @Test
        void someoneGivingUpOutOfTurnDoesntChangeWhoseTurnItIs() {
            three.resign("chi", at(1));

            assertThat(three.currentPlayer()).isEqualTo("an");
            assertThat(three.deadline()).isEqualTo(at(15));
            assertThat(three.isOut("chi")).isTrue();
        }
    }

    @Nested
    class SeedingTheFirstWord {

        @Test
        void theSeedCountsAsPlayedByTheCurrentPlayerAndPassesTheTurn() {
            Word seed = Word.of("hòa", "bình");
            game.seedFirstWord(seed, at(2));

            assertThat(game.chain()).containsExactly(seed);
            assertThat(game.wasPlayed(seed)).isTrue();
            assertThat(game.currentPlayer()).isEqualTo("binh");
            assertThat(game.deadline()).isEqualTo(at(17));
        }

        @Test
        void theNextWordMustContinueTheSeedAndTheSeedCannotBePlayedAgain() {
            game.seedFirstWord(Word.of("hòa", "bình"), START);

            assertThat(game.play("binh", "học sinh", at(1))).isEqualTo(new Rejected(Reason.WRONG_START));
            assertThat(game.play("binh", "bình minh", at(1))).isInstanceOf(Accepted.class);
        }

        @Test
        void onlyAnEmptyRunningGameCanBeSeeded() {
            game.play("an", "hòa bình", START);
            assertThatThrownBy(() -> game.seedFirstWord(Word.of("an", "toàn"), START))
                    .isInstanceOf(IllegalStateException.class);
        }
    }
}
