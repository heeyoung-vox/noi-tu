package vn.io.vohuydang.noi_tu_backend.history;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.SliceImpl;

import vn.io.vohuydang.noi_tu_backend.player.Player;
import vn.io.vohuydang.noi_tu_backend.player.PlayerRepository;

class HistoryServiceTest {

    private static final Instant T1 = Instant.parse("2026-12-04T10:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-04T11:00:00Z");

    private final GamePlayerRepository gamePlayers = mock(GamePlayerRepository.class);
    private final GameRecordRepository games = mock(GameRecordRepository.class);
    private final PlayerRepository players = mock(PlayerRepository.class);
    private final HistoryService service = new HistoryService(gamePlayers, games, players);

    private final Player me = new Player("Me", T1);
    private final Player rival = new Player("Rival", T1);

    @Test
    void buildsAPageWithOpponentsAndRatingChangeUsingOneQueryEach() {
        UUID quick = UUID.randomUUID();
        UUID solo = UUID.randomUUID();
        List<GamePlayer> mine = List.of(
                new GamePlayer(quick, me.getId(), GamePlayer.Result.WON, 16, T2),
                new GamePlayer(solo, me.getId(), GamePlayer.Result.LOST, null, T1));
        given(gamePlayers.findByIdPlayerIdOrderByEndedAtDescIdGameIdDesc(any(), any(Pageable.class)))
                .willReturn(new SliceImpl<>(mine, org.springframework.data.domain.PageRequest.of(0, 20), true));
        given(games.findAllById(anyCollection())).willReturn(List.of(
                new GameRecord(quick, GameMode.QUICK, T1, T2, 9, me.getId()),
                new GameRecord(solo, GameMode.SOLO, T1, T1, 3, null)));
        given(gamePlayers.findByIdGameIdIn(anyCollection())).willReturn(List.of(mine.get(0), mine.get(1),
                new GamePlayer(quick, rival.getId(), GamePlayer.Result.LOST, -16, T2)));
        given(players.findAllById(anyCollection())).willReturn(List.of(rival));

        HistoryPage page = service.page(me.getId(), 0, 20);

        assertThat(page.hasMore()).isTrue();
        assertThat(page.items()).containsExactly(
                new HistoryItem(quick, GameMode.QUICK, T2, "WON", 9, List.of("Rival"), 16),
                new HistoryItem(solo, GameMode.SOLO, T1, "LOST", 3, List.of(), null));
        verify(gamePlayers, times(1)).findByIdGameIdIn(anyCollection());
        verify(players, times(1)).findAllById(anyCollection());
        verify(games, times(1)).findAllById(anyCollection());
    }

    @Test
    void clampsTheSizeAndAnEmptyPageSkipsTheOtherQueries() {
        given(gamePlayers.findByIdPlayerIdOrderByEndedAtDescIdGameIdDesc(any(), any(Pageable.class)))
                .willReturn(new SliceImpl<>(List.of()));

        HistoryPage page = service.page(me.getId(), -3, 500);

        assertThat(page).isEqualTo(new HistoryPage(List.of(), false));
        ArgumentCaptor<Pageable> request = ArgumentCaptor.forClass(Pageable.class);
        verify(gamePlayers).findByIdPlayerIdOrderByEndedAtDescIdGameIdDesc(any(), request.capture());
        assertThat(request.getValue().getPageSize()).isEqualTo(50);
        assertThat(request.getValue().getPageNumber()).isZero();
        verify(games, org.mockito.Mockito.never()).findAllById(anyCollection());
    }
}
