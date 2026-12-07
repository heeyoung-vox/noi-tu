package vn.io.vohuydang.noi_tu_backend.daily;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface DailyScoreRepository extends JpaRepository<DailyScore, DailyScore.Key> {

    /** The day's best first; whoever reached the length first ranks higher. One query, nicknames joined in. */
    @Query("""
            select new vn.io.vohuydang.noi_tu_backend.daily.DailyRow(p.nickname, s.bestLength)
            from DailyScore s join Player p on p.id = s.id.playerId
            where s.id.date = :date
            order by s.bestLength desc, s.updatedAt asc, p.id asc""")
    List<DailyRow> leaderboard(@Param("date") LocalDate date, Pageable limit);
}
