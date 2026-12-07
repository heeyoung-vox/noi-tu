package vn.io.vohuydang.noi_tu_backend.game;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.io.vohuydang.noi_tu_backend.game.GameTest.DICTIONARY;
import static vn.io.vohuydang.noi_tu_backend.game.GameTest.RULES;
import static vn.io.vohuydang.noi_tu_backend.game.GameTest.START;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Random;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;

import vn.io.vohuydang.noi_tu_backend.dictionary.Dictionary;
import vn.io.vohuydang.noi_tu_backend.dictionary.DictionaryConfig;
import vn.io.vohuydang.noi_tu_backend.dictionary.Word;

class HardBotTest {

    private final HardBot bot = new HardBot(DICTIONARY, new Random(42));

    @Test
    void playsTheTrapThatLeavesYouNoAnswer() {
        Game game = new Game(DICTIONARY, RULES, List.of("an", "bot"), START);
        game.play("an", "bình an", START);

        // "an bình" leaves you "bình minh"; "an toàn" leaves you nothing (no word starts with "toàn").
        assertThat(bot.choose(game)).contains(Word.of("an", "toàn"));
    }

    @RepeatedTest(20)
    void opensWithAWordThePlayerCanAnswer() {
        Game game = new Game(DICTIONARY, RULES, List.of("bot", "an"), START);

        Word opening = new HardBot(DICTIONARY, new Random()).choose(game).orElseThrow();

        assertThat(DICTIONARY.isDeadEnd(opening.last())).isFalse();
    }

    @Test
    void neverRepeatsAWord() {
        Game game = new Game(DICTIONARY, RULES, List.of("bot", "an"), START);
        game.play("bot", "bình an", START);
        game.play("an", "an bình", START);

        assertThat(bot.choose(game)).contains(Word.of("bình", "minh"));
    }

    @Test
    void hasNothingAfterADeadEnd() {
        Game game = new Game(DICTIONARY, RULES, List.of("bot", "an"), START);
        game.play("bot", "minh mẫn", START);

        assertThat(bot.choose(game)).isEmpty();
    }

    /** On the real word list the hard bot beats the easy bot far more often than not, whoever moves first. */
    @ParameterizedTest(name = "seed {0}")
    @ValueSource(longs = {1, 2, 3, 4, 5, 6})
    void beatsTheEasyBotOnTheRealWordList(long seed) throws IOException {
        Dictionary dictionary = DictionaryConfig.load(new ClassPathResource(DictionaryConfig.WORDS_FILE));
        int hardWins = 0;
        for (int round = 0; round < 4; round++) {
            boolean hardFirst = round % 2 == 0;
            List<String> order = hardFirst ? List.of("hard", "easy") : List.of("easy", "hard");
            Instant now = START;
            Game game = new Game(dictionary, GameRules.STANDARD, order, now);
            HardBot hard = new HardBot(dictionary, new Random(seed + round));
            EasyBot easy = new EasyBot(dictionary, new Random(seed * 7 + round));
            while (!game.isFinished()) {
                now = now.plusSeconds(1);
                String player = game.currentPlayer();
                Optional<Word> word = (player.equals("hard") ? hard.choose(game) : easy.choose(game));
                if (word.isPresent()) {
                    game.play(player, word.get().toString(), now);
                } else {
                    game.resign(player, now);
                }
            }
            if (game.winner().orElseThrow().equals("hard")) {
                hardWins++;
            }
        }
        assertThat(hardWins).isGreaterThanOrEqualTo(3);
    }
}
