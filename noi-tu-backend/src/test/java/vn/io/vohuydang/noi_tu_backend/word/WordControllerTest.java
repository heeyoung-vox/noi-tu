package vn.io.vohuydang.noi_tu_backend.word;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(WordController.class)
class WordControllerTest {

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private WordService wordService;

    @Test
    void returnsTheServiceResultAsJson() {
        given(wordService.check("hoà bình"))
                .willReturn(new WordCheckResult(true, "hòa bình", "bình", 2, List.of("bình an", "bình minh")));

        assertThat(mvc.get().uri("/api/words/check").param("text", "hoà bình"))
                .hasStatusOk()
                .bodyJson().isLenientlyEqualTo("""
                        {"valid": true, "word": "hòa bình", "lastSyllable": "bình",
                         "nextWordCount": 2, "nextWordExamples": ["bình an", "bình minh"]}
                        """);
    }

    @Test
    void anUnknownWordIsStillA200() {
        given(wordService.check("abc xyz")).willReturn(WordCheckResult.notFound());

        assertThat(mvc.get().uri("/api/words/check").param("text", "abc xyz"))
                .hasStatusOk()
                .bodyJson().extractingPath("$.valid").isEqualTo(false);
    }

    @Test
    void blankTextIsABadRequestWithProblemDetail() {
        assertThat(mvc.get().uri("/api/words/check").param("text", "   "))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType("application/problem+json");
        verify(wordService, never()).check(anyString());
    }

    @Test
    void missingTextIsABadRequest() {
        assertThat(mvc.get().uri("/api/words/check")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void tooLongTextIsABadRequest() {
        assertThat(mvc.get().uri("/api/words/check").param("text", "a".repeat(WordController.MAX_LENGTH + 1)))
                .hasStatus(HttpStatus.BAD_REQUEST);
        verify(wordService, never()).check(anyString());
    }
}
