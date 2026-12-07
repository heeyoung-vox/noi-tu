package vn.io.vohuydang.noi_tu_backend.events;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import vn.io.vohuydang.noi_tu_backend.player.AssignedIdEntity;

/** One analytics event (the {@code events} table). {@code props} is JSON text. */
@Entity
@Table(name = "events")
class Event extends AssignedIdEntity<UUID> {

    @Id
    private UUID id;

    @Column(name = "player_id")
    private UUID playerId;

    @Column(nullable = false, length = 40)
    private String name;

    @Column(columnDefinition = "text")
    private String props;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Event() {
        // for JPA
    }

    Event(UUID playerId, String name, String props, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.playerId = playerId;
        this.name = name;
        this.props = props;
        this.createdAt = createdAt;
    }

    @Override
    public UUID getId() {
        return id;
    }

    UUID getPlayerId() {
        return playerId;
    }

    String getName() {
        return name;
    }

    String getProps() {
        return props;
    }
}
