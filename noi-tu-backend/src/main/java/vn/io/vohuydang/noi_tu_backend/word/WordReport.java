package vn.io.vohuydang.noi_tu_backend.word;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import vn.io.vohuydang.noi_tu_backend.player.AssignedIdEntity;

/** A player saying "this word is missing" (the {@code word_reports} table). A person reviews these; nothing is added automatically. */
@Entity
@Table(name = "word_reports")
class WordReport extends AssignedIdEntity<UUID> {

    @Id
    private UUID id;

    @Column(name = "player_id", nullable = false)
    private UUID playerId;

    @Column(nullable = false, length = 60)
    private String text;

    @Column(length = 200)
    private String note;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(nullable = false, length = 10, insertable = false, updatable = false)
    private String status;

    protected WordReport() {
        // for JPA
    }

    WordReport(UUID playerId, String text, String note, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.playerId = playerId;
        this.text = text;
        this.note = note;
        this.createdAt = createdAt;
    }

    @Override
    public UUID getId() {
        return id;
    }

    UUID getPlayerId() {
        return playerId;
    }

    String getText() {
        return text;
    }

    String getNote() {
        return note;
    }
}
