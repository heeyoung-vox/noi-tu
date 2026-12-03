package vn.io.vohuydang.noi_tu_backend.game;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.io.vohuydang.noi_tu_backend.game.GameTest.DICTIONARY;
import static vn.io.vohuydang.noi_tu_backend.game.GameTest.RULES;
import static vn.io.vohuydang.noi_tu_backend.game.GameTest.START;

import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import vn.io.vohuydang.noi_tu_backend.dictionary.Dictionary;
import vn.io.vohuydang.noi_tu_backend.dictionary.Word;

class EasyBotTest {

    private final Game game = new Game(DICTIONARY, RULES, List.of("bot", "an"), START);
    private final EasyBot bot = new EasyBot(DICTIONARY, new Random(42));

    @RepeatedTest(20)
    void opensWithAWordThePlayerCanAnswer() {
        Word opening = new EasyBot(DICTIONARY, new Random()).choose(game).orElseThrow();

        assertThat(DICTIONARY.isDeadEnd(opening.last())).isFalse();
    }

    @RepeatedTest(20)
    void neverOpensWithAWordWhoseOnlyAnswerIsItself() {
        Dictionary loop = new Dictionary(Stream.of("ba ba", "học sinh", "sinh viên")
                .map(w -> Word.of(w.split(" "))).toList());
        Game game = new Game(loop, RULES, List.of("bot", "an"), START);

        assertThat(new EasyBot(loop, new Random()).choose(game)).contains(Word.of("học", "sinh"));
    }

    @Test
    void answersWithAWordThatChains() {
        Game playerFirst = new Game(DICTIONARY, RULES, List.of("an", "bot"), START);
        playerFirst.play("an", "bình an", START);

        assertThat(bot.choose(playerFirst)).hasValueSatisfying(word -> {
            assertThat(word.first()).isEqualTo("an");
            assertThat(word).isIn(Word.of("an", "bình"), Word.of("an", "toàn"));
        });
    }

    @Test
    void neverRepeatsAWord() {
        game.play("bot", "bình an", START);
        game.play("an", "an bình", START);

        // After "an bình" the words starting with "bình" are "bình minh" and "bình an", but "bình an" was played.
        assertThat(bot.choose(game)).contains(Word.of("bình", "minh"));
    }

    @RepeatedTest(20)
    void prefersAWordThatLeavesYouAnAnswer() {
        Game playerFirst = new Game(DICTIONARY, RULES, List.of("an", "bot"), START);
        playerFirst.play("an", "bình an", START);

        // "an toàn" would trap you (nothing starts with "toàn"); "an bình" leaves you "bình minh".
        assertThat(new EasyBot(DICTIONARY, new Random()).choose(playerFirst)).contains(Word.of("an", "bình"));
    }

    @Test
    void playsATrapOnlyWhenEveryOptionIsOne() {
        game.play("bot", "hòa bình", START);
        game.play("an", "bình minh", START);

        // "minh mẫn" is the only word starting with "minh", and nothing starts with "mẫn".
        assertThat(bot.choose(game)).contains(Word.of("minh", "mẫn"));
    }

    @Test
    void hasNothingAfterADeadEnd() {
        game.play("bot", "minh mẫn", START);

        assertThat(bot.choose(game)).isEmpty();
    }
}
