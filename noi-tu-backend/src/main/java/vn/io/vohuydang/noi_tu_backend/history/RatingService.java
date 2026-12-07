package vn.io.vohuydang.noi_tu_backend.history;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.io.vohuydang.noi_tu_backend.player.Player;
import vn.io.vohuydang.noi_tu_backend.player.PlayerRepository;

/** Reads quick-match ratings. Writing them is {@link GameHistory}'s job, in the same transaction as the game row. */
@Service
public class RatingService {

    public record MyRating(int rating, int games) {
    }

    public record LeaderboardRow(int rank, String nickname, int rating) {
    }

    private final PlayerRepository players;

    RatingService(PlayerRepository players) {
        this.players = players;
    }

    @Transactional(readOnly = true)
    public MyRating of(UUID player) {
        Player p = players.findById(player).orElseThrow();
        return new MyRating(p.getRating(), p.getRatedGames());
    }

    /** The top 20 with at least one rated game. Rank is the position in the list (ties keep the earlier account first). */
    @Transactional(readOnly = true)
    public List<LeaderboardRow> leaderboard() {
        List<Player> top = players.findTop20ByRatedGamesGreaterThanOrderByRatingDescCreatedAtAsc(0);
        return IntStream.range(0, top.size())
                .mapToObj(i -> new LeaderboardRow(i + 1, top.get(i).getNickname(), top.get(i).getRating())).toList();
    }
}
