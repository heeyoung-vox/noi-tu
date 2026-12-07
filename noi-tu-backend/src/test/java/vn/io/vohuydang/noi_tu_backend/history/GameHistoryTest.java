package vn.io.vohuydang.noi_tu_backend.history;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import vn.io.vohuydang.noi_tu_backend.daily.DailyScores;
import vn.io.vohuydang.noi_tu_backend.player.Player;
import vn.io.vohuydang.noi_tu_backend.player.PlayerRepository;

class GameHistoryTest {

    private static final Instant START = Instant.parse("2026-12-04T10:00:00Z");
    private static final Instant END = Instant.parse("2026-12-04T10:02:00Z");

    private final GameRecordRepository games = mock(GameRecordRepository.class);
    private final GamePlayerRepository gamePlayers = mock(GamePlayerRepository.class);
    private final PlayerRepository players = mock(PlayerRepository.class);
    private final DailyScores dailyScores = mock(DailyScores.class);
    private final GameHistory history = new GameHistory(games, gamePlayers, players, dailyScores);

    private final UUID gameId = UUID.randomUUID();
    private final Player winner = new Player("Win", START);
    private final Player loser = new Player("Lose", START);

    private GameResult result(GameMode mode, List<String> humans, String winnerId, LocalDate daily) {
        return new GameResult(gameId.toString(), mode, START, END, 7, humans, winnerId, daily);
    }

    private List<GamePlayer> savedRows() {
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<GamePlayer>> rows = ArgumentCaptor.forClass(List.class);
        verify(gamePlayers).saveAll(rows.capture());
        return rows.getValue();
    }

    private void bothPlayersExist() {
        given(players.lockAllById(anyCollection())).willReturn(List.of(winner, loser));
    }

    @Test
    void aQuickMatchBetweenTwoPeopleStoresTheGameAndMovesBothRatings() {
        bothPlayersExist();
        String w = winner.getId().toString();
        String l = loser.getId().toString();

        history.save(result(GameMode.QUICK, List.of(l, w), w, null));

        ArgumentCaptor<GameRecord> game = ArgumentCaptor.forClass(GameRecord.class);
        verify(games).save(game.capture());
        assertThat(game.getValue().getMode()).isEqualTo(GameMode.QUICK);
        assertThat(game.getValue().getWords()).isEqualTo(7);
        assertThat(winner.getRating()).isEqualTo(1016);
        assertThat(loser.getRating()).isEqualTo(984);
        assertThat(winner.getRatedGames()).isEqualTo(1);
        List<GamePlayer> rows = savedRows();
        assertThat(rows).extracting(GamePlayer::getResult).containsExactly(GamePlayer.Result.LOST, GamePlayer.Result.WON);
        assertThat(rows).extracting(GamePlayer::getRatingChange).containsExactly(-16, 16);
    }

    @Test
    void ratingsAreComputedFromTheOldValuesOfBothPlayers() {
        bothPlayersExist();
        winner.applyRatedGame(800);
        loser.applyRatedGame(1200);

        history.save(result(GameMode.QUICK, List.of(winner.getId().toString(), loser.getId().toString()),
                winner.getId().toString(), null));

        // The 800 beat the 1200: +/-(32 * 0.9091) = 29 each way
        assertThat(winner.getRating()).isEqualTo(829);
        assertThat(loser.getRating()).isEqualTo(1171);
    }

    @Test
    void storingTheSameGameTwiceStoresItOnce() {
        bothPlayersExist();
        String w = winner.getId().toString();
        String l = loser.getId().toString();
        GameResult finished = result(GameMode.QUICK, List.of(w, l), w, null);
        given(games.existsById(gameId)).willReturn(false, true);

        history.save(finished);
        history.save(finished);

        verify(games, times(1)).save(any(GameRecord.class));
        verify(gamePlayers, times(1)).saveAll(anyCollection());
        assertThat(winner.getRatedGames()).isEqualTo(1);
    }

    @Test
    void aFriendRoomGameChangesNoRating() {
        String w = winner.getId().toString();

        history.save(result(GameMode.ROOM, List.of(w, loser.getId().toString()), w, null));

        verify(players, never()).lockAllById(anyCollection());
        assertThat(winner.getRating()).isEqualTo(1000);
        assertThat(savedRows()).extracting(GamePlayer::getRatingChange).containsOnlyNulls();
    }

    @Test
    void aGameAgainstTheBotIsOneRowAndNoRatingEvenWhenTheBotWon() {
        history.save(result(GameMode.SOLO, List.of(winner.getId().toString()), null, null));

        List<GamePlayer> rows = savedRows();
        assertThat(rows).hasSize(1);
        assertThat(rows.getFirst().getResult()).isEqualTo(GamePlayer.Result.LOST);
        verify(players, never()).lockAllById(anyCollection());
    }

    @Test
    void aQuickMatchThatFellBackToTheBotIsNotRated() {
        history.save(result(GameMode.QUICK, List.of(winner.getId().toString()), winner.getId().toString(), null));

        verify(players, never()).lockAllById(anyCollection());
    }

    @Test
    void aDailyGameRecordsItsChainLengthAsTheScore() {
        LocalDate date = LocalDate.of(2026, 12, 4);
        history.save(result(GameMode.DAILY, List.of(winner.getId().toString()), null, date));

        verify(dailyScores).recordBest(date, winner.getId(), 7, END);
    }

    @Test
    void otherModesNeverTouchDailyScores() {
        history.save(result(GameMode.SOLO, List.of(winner.getId().toString()), null, null));

        verify(dailyScores, never()).recordBest(any(), any(), anyInt(), any());
    }
}
