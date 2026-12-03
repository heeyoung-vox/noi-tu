package vn.io.vohuydang.noi_tu_backend.player;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** One signed-in device. Only the token's hash is stored, and it is also the key to look the player up by. */
@Entity
@Table(name = "player_tokens")
public class PlayerToken extends AssignedIdEntity<String> {

    @Id
    @Column(name = "token_hash", length = 64)
    private String tokenHash;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id")
    private Player player;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected PlayerToken() {
        // for JPA
    }

    PlayerToken(String tokenHash, Player player, Instant createdAt) {
        this.tokenHash = tokenHash;
        this.player = player;
        this.createdAt = createdAt;
    }

    @Override
    public String getId() {
        return tokenHash;
    }

    public Player getPlayer() {
        return player;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
