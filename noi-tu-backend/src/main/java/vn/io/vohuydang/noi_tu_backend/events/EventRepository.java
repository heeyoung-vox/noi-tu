package vn.io.vohuydang.noi_tu_backend.events;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface EventRepository extends JpaRepository<Event, UUID> {
}
