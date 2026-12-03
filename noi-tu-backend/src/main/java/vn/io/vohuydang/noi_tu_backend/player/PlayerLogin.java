package vn.io.vohuydang.noi_tu_backend.player;

import java.io.Serializable;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** A provider account (Google, later Facebook and TikTok) that signs in to a player. A guest has none. */
@Entity
@Table(name = "player_logins")
public class PlayerLogin extends AssignedIdEntity<PlayerLogin.Key> {

    /** Which provider, and that provider's permanent id for the account. */
    @Embeddable
    public record Key(String provider, String subject) implements Serializable {
    }

    @EmbeddedId
    private Key id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id")
    private Player player;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected PlayerLogin() {
        // for JPA
    }

    PlayerLogin(Key id, Player player, Instant createdAt) {
        this.id = id;
        this.player = player;
        this.createdAt = createdAt;
    }

    @Override
    public Key getId() {
        return id;
    }

    public Player getPlayer() {
        return player;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
