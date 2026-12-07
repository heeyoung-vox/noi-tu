package vn.io.vohuydang.noi_tu_backend.player;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface PlayerRepository extends JpaRepository<Player, UUID> {

    /**
     * Loads these players and locks their rows until the transaction ends, so two games finishing at once can't both
     * read the same old rating and overwrite each other. Ordered by id: everyone locks in the same order, so two
     * transactions can't wait for each other (deadlock).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Player p where p.id in :ids order by p.id")
    List<Player> lockAllById(@Param("ids") Collection<UUID> ids);

    /** The rating leaderboard: only players with a rated game, best first, earliest account wins a tie. */
    List<Player> findTop20ByRatedGamesGreaterThanOrderByRatingDescCreatedAtAsc(int ratedGames);
}
