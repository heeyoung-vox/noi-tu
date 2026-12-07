package vn.io.vohuydang.noi_tu_backend.word;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import vn.io.vohuydang.noi_tu_backend.player.PlayerPrincipal;

@RestController
class WordReportController {

    private final WordReportService service;

    WordReportController(WordReportService service) {
        this.service = service;
    }

    /** Always 204 for an accepted report, including a repeat of one already sent. 400 for bad input, 429 over the daily limit. */
    @PostMapping("/api/words/reports")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void report(@AuthenticationPrincipal PlayerPrincipal me, @RequestBody WordReportRequest request) {
        service.report(me.id(), request.text(), request.note());
    }
}
