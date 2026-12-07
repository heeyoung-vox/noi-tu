package vn.io.vohuydang.noi_tu_backend.history;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import vn.io.vohuydang.noi_tu_backend.player.AssignedIdEntity;

/** One person's part in one game (the {@code game_players} table). */
@Entity
@Table(name = "game_players")
class GamePlayer extends AssignedIdEntity<GamePlayer.Key> {

    enum Result { WON, LOST }

    @Embeddable
    record Key(@Column(name = "game_id") UUID gameId, @Column(name = "player_id") UUID playerId)
            implements Serializable {
    }

    @EmbeddedId
    private Key id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 4)
    private Result result;

    @Column(name = "rating_change")
    private Integer ratingChange;

    @Column(name = "ended_at", nullable = false)
    private Instant endedAt;

    protected GamePlayer() {
        // for JPA
    }

    GamePlayer(UUID gameId, UUID playerId, Result result, Integer ratingChange, Instant endedAt) {
        this.id = new Key(gameId, playerId);
        this.result = result;
        this.ratingChange = ratingChange;
        this.endedAt = endedAt;
    }

    @Override
    public Key getId() {
        return id;
    }

    Result getResult() {
        return result;
    }

    Integer getRatingChange() {
        return ratingChange;
    }

    Instant getEndedAt() {
        return endedAt;
    }
}
