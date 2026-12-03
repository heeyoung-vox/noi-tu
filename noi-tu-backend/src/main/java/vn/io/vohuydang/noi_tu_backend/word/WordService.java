package vn.io.vohuydang.noi_tu_backend.word;

import java.util.List;

import org.springframework.stereotype.Service;

import vn.io.vohuydang.noi_tu_backend.dictionary.Dictionary;
import vn.io.vohuydang.noi_tu_backend.dictionary.Word;

@Service
public class WordService {

    static final int EXAMPLE_LIMIT = 5;

    private final Dictionary dictionary;

    public WordService(Dictionary dictionary) {
        this.dictionary = dictionary;
    }

    public WordCheckResult check(String text) {
        return dictionary.find(text).map(this::describe).orElseGet(WordCheckResult::notFound);
    }

    private WordCheckResult describe(Word word) {
        List<Word> next = dictionary.wordsStartingWith(word.last());
        List<String> examples = next.stream().limit(EXAMPLE_LIMIT).map(Word::toString).toList();
        return new WordCheckResult(true, word.toString(), word.last(), next.size(), examples);
    }
}
