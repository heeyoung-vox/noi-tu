package vn.io.vohuydang.noi_tu_backend.history;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import vn.io.vohuydang.noi_tu_backend.player.AssignedIdEntity;

/** One finished game (the {@code games} table). Named GameRecord because {@code game.Game} is the engine. */
@Entity
@Table(name = "games")
class GameRecord extends AssignedIdEntity<UUID> {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private GameMode mode;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "ended_at", nullable = false)
    private Instant endedAt;

    @Column(nullable = false)
    private int words;

    @Column(name = "winner_player_id")
    private UUID winnerPlayerId;

    protected GameRecord() {
        // for JPA
    }

    GameRecord(UUID id, GameMode mode, Instant startedAt, Instant endedAt, int words, UUID winnerPlayerId) {
        this.id = id;
        this.mode = mode;
        this.startedAt = startedAt;
        this.endedAt = endedAt;
        this.words = words;
        this.winnerPlayerId = winnerPlayerId;
    }

    @Override
    public UUID getId() {
        return id;
    }

    GameMode getMode() {
        return mode;
    }

    Instant getEndedAt() {
        return endedAt;
    }

    int getWords() {
        return words;
    }
}
