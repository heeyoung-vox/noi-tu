package vn.io.vohuydang.noi_tu_backend.word;

import org.springframework.stereotype.Service;

import vn.io.vohuydang.noi_tu_backend.dictionary.Dictionary;
import vn.io.vohuydang.noi_tu_backend.dictionary.Word;

@Service
public class WordService {

    private final Dictionary dictionary;

    public WordService(Dictionary dictionary) {
        this.dictionary = dictionary;
    }

    public WordCheckResult check(String text) {
        return dictionary.find(text).map(this::describe).orElseGet(WordCheckResult::notFound);
    }

    private WordCheckResult describe(Word word) {
        int nextWordCount = dictionary.wordsStartingWith(word.last()).size();
        return new WordCheckResult(true, word.toString(), word.last(), nextWordCount);
    }
}
