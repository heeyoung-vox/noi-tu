package vn.io.vohuydang.noi_tu_backend.word;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface WordReportRepository extends JpaRepository<WordReport, UUID> {

    boolean existsByPlayerIdAndText(UUID playerId, String text);

    /** Uses the (player_id, created_at) index. */
    long countByPlayerIdAndCreatedAtGreaterThanEqual(UUID playerId, Instant since);
}
