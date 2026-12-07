package vn.io.vohuydang.noi_tu_backend.game;

import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;

import vn.io.vohuydang.noi_tu_backend.dictionary.Dictionary;
import vn.io.vohuydang.noi_tu_backend.dictionary.Word;

/**
 * The easy bot: a random unused word that chains, and it never traps you on purpose. It prefers words that leave you
 * at least one unused answer; only if every option is a trap does it play one. Its opening word always leaves you an
 * answer too (not a dead end, and not a word like "ba ba" whose only continuation is itself).
 */
public final class EasyBot implements Bot {

    private final Dictionary dictionary;
    private final RandomGenerator random;
    private final List<Word> openings;

    public EasyBot(Dictionary dictionary, RandomGenerator random) {
        this.dictionary = dictionary;
        this.random = random;
        this.openings = openingWords(dictionary);
    }

    /** Words a game may open with: at least one other word continues them. Also where the daily start word comes from. */
    public static List<Word> openingWords(Dictionary dictionary) {
        return dictionary.words().stream()
                .filter(word -> dictionary.wordsStartingWith(word.last()).stream().anyMatch(next -> !next.equals(word)))
                .toList();
    }

    @Override
    public Optional<Word> choose(Game game) {
        List<Word> options = game.lastWord()
                .map(last -> dictionary.wordsStartingWith(last.last()))
                .orElse(openings)
                .stream()
                .filter(word -> !game.wasPlayed(word))
                .toList();
        List<Word> fair = options.stream().filter(word -> leavesAnAnswer(game, word)).toList();
        List<Word> pool = fair.isEmpty() ? options : fair;
        return pool.isEmpty() ? Optional.empty() : Optional.of(pool.get(random.nextInt(pool.size())));
    }

    /** True if, after this word, the other player still has a word they could play. */
    private boolean leavesAnAnswer(Game game, Word word) {
        return dictionary.wordsStartingWith(word.last()).stream()
                .anyMatch(next -> !next.equals(word) && !game.wasPlayed(next));
    }
}
