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

    /** Quick-match Elo. Starts at {@link #START_RATING}. */
    @Column(nullable = false)
    private int rating = START_RATING;

    @Column(name = "rated_games", nullable = false)
    private int ratedGames;

    public static final int START_RATING = 1000;

    protected Player() {
        // for JPA
    }

    public Player(String nickname, Instant createdAt) {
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

    public int getRating() {
        return rating;
    }

    public int getRatedGames() {
        return ratedGames;
    }

    /** Sets the rating after a rated game and counts the game. */
    public void applyRatedGame(int newRating) {
        this.rating = newRating;
        this.ratedGames++;
    }
}
