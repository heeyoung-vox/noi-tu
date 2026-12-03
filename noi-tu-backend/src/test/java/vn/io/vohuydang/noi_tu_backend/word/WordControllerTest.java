package vn.io.vohuydang.noi_tu_backend.word;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import vn.io.vohuydang.noi_tu_backend.SecurityConfig;
import vn.io.vohuydang.noi_tu_backend.player.PlayerTokenIntrospector;
import vn.io.vohuydang.noi_tu_backend.player.ProviderLoginSuccessHandler;

@WebMvcTest(WordController.class)
@Import(SecurityConfig.class)
class WordControllerTest {

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private WordService wordService;

    @MockitoBean
    private PlayerTokenIntrospector introspector;

    @MockitoBean
    private ProviderLoginSuccessHandler providerLoginSuccess;

    @Test
    void returnsTheServiceResultAsJson() {
        given(wordService.check("hoà bình"))
                .willReturn(new WordCheckResult(true, "hòa bình", "bình", 76));

        assertThat(mvc.get().uri("/api/words/check").param("text", "hoà bình"))
                .hasStatusOk()
                .bodyJson().isStrictlyEqualTo("""
                        {"valid": true, "word": "hòa bình", "lastSyllable": "bình", "nextWordCount": 76}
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
