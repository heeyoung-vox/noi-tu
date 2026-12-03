package vn.io.vohuydang.noi_tu_backend.word;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/words")
class WordController {

    static final int MAX_LENGTH = 60;

    private final WordService wordService;

    WordController(WordService wordService) {
        this.wordService = wordService;
    }

    /** An unknown word is a normal answer (200, valid=false). Blank or oversized input is a 400. */
    @GetMapping("/check")
    WordCheckResult check(@RequestParam @NotBlank @Size(max = MAX_LENGTH) String text) {
        return wordService.check(text);
    }
}
