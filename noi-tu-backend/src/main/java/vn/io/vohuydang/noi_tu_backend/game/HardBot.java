package vn.io.vohuydang.noi_tu_backend.game;

import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;

import vn.io.vohuydang.noi_tu_backend.dictionary.Dictionary;
import vn.io.vohuydang.noi_tu_backend.dictionary.Word;

/**
 * The hard bot: it plays the word that leaves you the fewest unused answers. A word ending in a dead-end syllable
 * leaves none, so you lose on the spot; failing that it squeezes you into a syllable with one or two ways out.
 * Ties are broken at random so games differ. Its opening word still leaves you an answer, so a game never ends
 * before you have played.
 */
public final class HardBot implements Bot {

    private final Dictionary dictionary;
    private final RandomGenerator random;
    private final List<Word> openings;

    public HardBot(Dictionary dictionary, RandomGenerator random) {
        this.dictionary = dictionary;
        this.random = random;
        this.openings = dictionary.words().stream()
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
        if (options.isEmpty()) {
            return Optional.empty();
        }
        int fewest = options.stream().mapToInt(word -> answersLeft(game, word)).min().orElseThrow();
        List<Word> best = options.stream().filter(word -> answersLeft(game, word) == fewest).toList();
        return Optional.of(best.get(random.nextInt(best.size())));
    }

    /** How many unused words the other player could answer this word with. */
    private int answersLeft(Game game, Word word) {
        return (int) dictionary.wordsStartingWith(word.last()).stream()
                .filter(next -> !next.equals(word) && !game.wasPlayed(next))
                .count();
    }
}
