package vn.io.vohuydang.noi_tu_backend.events;

import java.util.Map;

import jakarta.validation.constraints.NotBlank;

/** Body of POST /api/events. {@code props} is optional and small (at most 1 KB as JSON). */
record EventRequest(@NotBlank String name, Map<String, Object> props) {
}
