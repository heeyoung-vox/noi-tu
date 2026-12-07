package vn.io.vohuydang.noi_tu_backend.events;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import vn.io.vohuydang.noi_tu_backend.player.PlayerPrincipal;

@RestController
class EventController {

    private final EventService events;

    EventController(EventService events) {
        this.events = events;
    }

    /** The page reports something that only it can see (a click, an install prompt). */
    @PostMapping("/api/events")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void record(@AuthenticationPrincipal PlayerPrincipal me, @Valid @RequestBody EventRequest request) {
        events.recordFromClient(me.id(), request.name(), request.props());
    }
}
