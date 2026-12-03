package vn.io.vohuydang.noi_tu_backend.player;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Who someone is in the game. A guest is a player with no login attached; signing in only adds ways to prove it. */
@Entity
@Table(name = "players")
public class Player extends AssignedIdEntity<UUID> {

    @Id
    private UUID id;

    @Column(nullable = false, length = 20)
    private String nickname;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Player() {
        // for JPA
    }

    Player(String nickname, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.nickname = nickname;
        this.createdAt = createdAt;
    }

    @Override
    public UUID getId() {
        return id;
    }

    public String getNickname() {
        return nickname;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
