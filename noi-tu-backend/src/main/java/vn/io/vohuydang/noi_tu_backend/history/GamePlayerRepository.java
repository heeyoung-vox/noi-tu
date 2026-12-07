package vn.io.vohuydang.noi_tu_backend.history;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;

interface GamePlayerRepository extends JpaRepository<GamePlayer, GamePlayer.Key> {

    /** One player's games, newest first (the index on player_id, ended_at DESC). A Slice knows if there is a next page without a count query. */
    Slice<GamePlayer> findByIdPlayerIdOrderByEndedAtDescIdGameIdDesc(UUID playerId, Pageable pageable);

    /** Everyone who played these games: one query for a whole page. */
    List<GamePlayer> findByIdGameIdIn(Collection<UUID> gameIds);
}
