package vn.io.vohuydang.noi_tu_backend.daily;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Stores and reads the daily bests. A player's day keeps only their longest chain. */
@Service
public class DailyScores {

    static final int LEADERBOARD_SIZE = 20;

    private final DailyScoreRepository scores;

    DailyScores(DailyScoreRepository scores) {
        this.scores = scores;
    }

    /**
     * Keeps the best of the old and the new chain length. Joins the caller's transaction, so the score is stored (or
     * not) together with the game's history row.
     */
    @Transactional
    public void recordBest(LocalDate date, UUID player, int length, Instant now) {
        Optional<DailyScore> existing = scores.findById(new DailyScore.Key(date, player));
        if (existing.isPresent()) {
            existing.get().improve(length, now); // a managed entity: the change is saved when the transaction commits
        } else {
            scores.save(new DailyScore(date, player, length, now));
        }
    }

    @Transactional(readOnly = true)
    public Optional<Integer> bestOf(LocalDate date, UUID player) {
        return scores.findById(new DailyScore.Key(date, player)).map(DailyScore::getBestLength);
    }

    @Transactional(readOnly = true)
    public List<DailyRow> top(LocalDate date) {
        return scores.leaderboard(date, PageRequest.of(0, LEADERBOARD_SIZE));
    }
}
