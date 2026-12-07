package vn.io.vohuydang.noi_tu_backend.daily;

import java.io.Serializable;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import vn.io.vohuydang.noi_tu_backend.player.AssignedIdEntity;

/** A player's best chain length for one daily challenge date (the {@code daily_scores} table). */
@Entity
@Table(name = "daily_scores")
class DailyScore extends AssignedIdEntity<DailyScore.Key> {

    @Embeddable
    record Key(@Column(name = "challenge_date") LocalDate date, @Column(name = "player_id") UUID playerId)
            implements Serializable {
    }

    @EmbeddedId
    private Key id;

    @Column(name = "best_length", nullable = false)
    private int bestLength;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected DailyScore() {
        // for JPA
    }

    DailyScore(LocalDate date, UUID playerId, int bestLength, Instant updatedAt) {
        this.id = new Key(date, playerId);
        this.bestLength = bestLength;
        this.updatedAt = updatedAt;
    }

    @Override
    public Key getId() {
        return id;
    }

    int getBestLength() {
        return bestLength;
    }

    /** Keeps the better of the two lengths; a shorter or equal chain changes nothing (so the tie-break time stays). */
    void improve(int length, Instant now) {
        if (length > bestLength) {
            bestLength = length;
            updatedAt = now;
        }
    }
}
