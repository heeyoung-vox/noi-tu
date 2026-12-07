package vn.io.vohuydang.noi_tu_backend.history;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.io.vohuydang.noi_tu_backend.daily.DailyScores;
import vn.io.vohuydang.noi_tu_backend.history.GamePlayer.Result;
import vn.io.vohuydang.noi_tu_backend.player.Player;
import vn.io.vohuydang.noi_tu_backend.player.PlayerRepository;

/**
 * Writes one finished game to the database, all or nothing: the game, who played, the rating changes and the daily
 * score are one transaction, so a rating can never change without its history row (or the other way round).
 * Separate from {@link GameRecorder} because a {@code @Transactional} method only works when called from another bean.
 */
@Service
class GameHistory {

    private final GameRecordRepository games;
    private final GamePlayerRepository gamePlayers;
    private final PlayerRepository players;
    private final DailyScores dailyScores;

    GameHistory(GameRecordRepository games, GamePlayerRepository gamePlayers, PlayerRepository players,
            DailyScores dailyScores) {
        this.games = games;
        this.gamePlayers = gamePlayers;
        this.players = players;
        this.dailyScores = dailyScores;
    }

    /** Stores the game unless this game id is already stored (so running the finish code twice records it once). */
    @Transactional
    void save(GameResult result) {
        UUID gameId = UUID.fromString(result.id());
        if (games.existsById(gameId)) {
            return;
        }
        List<UUID> humans = result.humans().stream().map(UUID::fromString).toList();
        Map<UUID, Integer> ratingChanges = rate(result, humans);

        UUID winner = result.winner() == null ? null : UUID.fromString(result.winner());
        games.save(new GameRecord(gameId, result.mode(), result.startedAt(), result.endedAt(), result.words(), winner));
        List<GamePlayer> rows = new ArrayList<>();
        for (UUID human : humans) {
            rows.add(new GamePlayer(gameId, human, human.equals(winner) ? Result.WON : Result.LOST,
                    ratingChanges.get(human), result.endedAt()));
        }
        gamePlayers.saveAll(rows);

        if (result.mode() == GameMode.DAILY && result.dailyDate() != null) {
            for (UUID human : humans) {
                dailyScores.recordBest(result.dailyDate(), human, result.words(), result.endedAt());
            }
        }
    }

    /**
     * Elo for a quick match between two people; nobody's rating changes in any other game. Returns each player's
     * change. The two rows are locked first, so a concurrent game can't use an out-of-date rating.
     */
    private Map<UUID, Integer> rate(GameResult result, List<UUID> humans) {
        Map<UUID, Integer> changes = new HashMap<>();
        if (result.mode() != GameMode.QUICK || humans.size() != 2 || result.winner() == null) {
            return changes;
        }
        Map<UUID, Player> locked = new HashMap<>();
        players.lockAllById(humans).forEach(p -> locked.put(p.getId(), p));
        UUID first = humans.get(0);
        UUID second = humans.get(1);
        if (locked.size() != 2) {
            return changes;
        }
        Player a = locked.get(first);
        Player b = locked.get(second);
        int ratingA = a.getRating();
        int ratingB = b.getRating();
        boolean aWon = first.toString().equals(result.winner());
        a.applyRatedGame(Elo.update(ratingA, ratingB, aWon));
        b.applyRatedGame(Elo.update(ratingB, ratingA, !aWon));
        changes.put(first, a.getRating() - ratingA);
        changes.put(second, b.getRating() - ratingB);
        return changes;
    }
}
