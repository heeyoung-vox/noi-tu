package vn.io.vohuydang.noi_tu_backend.history;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.io.vohuydang.noi_tu_backend.player.Player;
import vn.io.vohuydang.noi_tu_backend.player.PlayerRepository;

/** Reads a player's finished games. A page costs four queries however long it is (no query per row). */
@Service
public class HistoryService {

    static final int MAX_SIZE = 50;

    private final GamePlayerRepository gamePlayers;
    private final GameRecordRepository games;
    private final PlayerRepository players;

    HistoryService(GamePlayerRepository gamePlayers, GameRecordRepository games, PlayerRepository players) {
        this.gamePlayers = gamePlayers;
        this.games = games;
        this.players = players;
    }

    /** Newest first. {@code size} is clamped to 1..50 and a negative page to 0. */
    @Transactional(readOnly = true)
    public HistoryPage page(UUID player, int page, int size) {
        PageRequest request = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_SIZE));
        Slice<GamePlayer> mine = gamePlayers.findByIdPlayerIdOrderByEndedAtDescIdGameIdDesc(player, request);
        if (mine.isEmpty()) {
            return new HistoryPage(List.of(), false);
        }
        List<UUID> gameIds = mine.stream().map(row -> row.getId().gameId()).toList();
        Map<UUID, GameRecord> recordById = games.findAllById(gameIds).stream()
                .collect(Collectors.toMap(GameRecord::getId, Function.identity()));

        // Everyone who played these games, then their nicknames: two queries for the whole page.
        List<GamePlayer> everyone = gamePlayers.findByIdGameIdIn(gameIds);
        Set<UUID> opponentIds = new HashSet<>();
        everyone.stream().filter(row -> !row.getId().playerId().equals(player))
                .forEach(row -> opponentIds.add(row.getId().playerId()));
        Map<UUID, String> nickname = players.findAllById(opponentIds).stream()
                .collect(Collectors.toMap(Player::getId, Player::getNickname));

        List<HistoryItem> items = new ArrayList<>();
        for (GamePlayer row : mine) {
            UUID gameId = row.getId().gameId();
            GameRecord record = recordById.get(gameId);
            if (record == null) {
                continue;
            }
            List<String> opponents = everyone.stream()
                    .filter(other -> other.getId().gameId().equals(gameId) && !other.getId().playerId().equals(player))
                    .map(other -> nickname.getOrDefault(other.getId().playerId(), "?"))
                    .sorted().toList();
            items.add(new HistoryItem(gameId, record.getMode(), row.getEndedAt(), row.getResult().name(),
                    record.getWords(), opponents, row.getRatingChange()));
        }
        return new HistoryPage(items, mine.hasNext());
    }
}
