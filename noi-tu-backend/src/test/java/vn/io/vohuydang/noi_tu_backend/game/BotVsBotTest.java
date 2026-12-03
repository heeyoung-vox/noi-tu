package vn.io.vohuydang.noi_tu_backend.game;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;

import vn.io.vohuydang.noi_tu_backend.dictionary.Dictionary;
import vn.io.vohuydang.noi_tu_backend.dictionary.DictionaryConfig;
import vn.io.vohuydang.noi_tu_backend.dictionary.Word;

/** Whole games between two easy bots on the real word list, a second apart per move. */
class BotVsBotTest {

    private static Dictionary dictionary;

    @BeforeAll
    static void loadTheRealWordList() throws IOException {
        dictionary = DictionaryConfig.load(new ClassPathResource(DictionaryConfig.WORDS_FILE));
    }

    @ParameterizedTest(name = "seed {0}")
    @ValueSource(longs = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10})
    void aGameBetweenTwoBotsEndsWithAWinnerAndAValidChain(long seed) {
        Instant now = Instant.parse("2026-12-03T10:00:00Z");
        Game game = new Game(dictionary, GameRules.STANDARD, List.of("bot-a", "bot-b"), now);
        Map<String, EasyBot> bots = Map.of(
                "bot-a", new EasyBot(dictionary, new Random(seed)),
                "bot-b", new EasyBot(dictionary, new Random(seed * 31)));

        while (!game.isFinished()) {
            now = now.plusSeconds(1);
            String player = game.currentPlayer();
            Optional<Word> word = bots.get(player).choose(game);
            if (word.isPresent()) {
                assertThat(game.play(player, word.get().toString(), now)).isInstanceOf(PlayResult.Accepted.class);
            } else {
                game.resign(player, now);
            }
        }

        List<Word> chain = game.chain();
        assertThat(chain).isNotEmpty();
        assertThat(new HashSet<>(chain)).hasSameSizeAs(chain);
        for (int i = 1; i < chain.size(); i++) {
            assertThat(chain.get(i).first()).isEqualTo(chain.get(i - 1).last());
        }
        // The last word left the loser without a reply, and the one who played it won.
        assertThat(dictionary.wordsStartingWith(chain.getLast().last())).allMatch(game::wasPlayed);
        String lastMover = chain.size() % 2 == 1 ? "bot-a" : "bot-b";
        assertThat(game.winner()).contains(lastMover);
    }
}
