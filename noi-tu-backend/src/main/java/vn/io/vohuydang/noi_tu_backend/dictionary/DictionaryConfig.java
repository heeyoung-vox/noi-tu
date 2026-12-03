package vn.io.vohuydang.noi_tu_backend.dictionary;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;

@Configuration
public class DictionaryConfig {

    public static final String WORDS_FILE = "dictionary/words.txt";

    private static final Logger log = LoggerFactory.getLogger(DictionaryConfig.class);

    @Bean
    Dictionary dictionary() throws IOException {
        long start = System.nanoTime();
        Dictionary dictionary = load(new ClassPathResource(WORDS_FILE));
        log.info("Loaded {} words, {} first syllables, {} dead ends from {} in {} ms",
                dictionary.size(), dictionary.firstSyllableCount(), dictionary.deadEndCount(),
                WORDS_FILE, (System.nanoTime() - start) / 1_000_000);
        return dictionary;
    }

    /** Each line is one word, two or more syllables separated by single spaces, already cleaned by clean_dictionary.py. */
    public static Dictionary load(Resource resource) throws IOException {
        List<Word> words = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                List<String> syllables = List.of(line.split(" ", -1));
                if (syllables.size() < 2 || syllables.contains("")) {
                    throw new IllegalStateException(
                            "Expected two or more syllables at " + WORDS_FILE + " line " + lineNumber + ": '" + line + "'");
                }
                words.add(new Word(syllables));
            }
        }
        return new Dictionary(words);
    }
}
