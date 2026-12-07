package vn.io.vohuydang.noi_tu_backend.daily;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import org.springframework.stereotype.Service;

/** Builds what GET /api/daily shows. */
@Service
public class DailyService {

    private final DailyChallenge challenge;
    private final DailyScores scores;

    DailyService(DailyChallenge challenge, DailyScores scores) {
        this.challenge = challenge;
        this.scores = scores;
    }

    public DailyView today(UUID player) {
        LocalDate date = challenge.today();
        List<DailyRow> rows = scores.top(date);
        List<DailyView.Entry> board = IntStream.range(0, rows.size())
                .mapToObj(i -> new DailyView.Entry(i + 1, rows.get(i).nickname(), rows.get(i).length())).toList();
        return new DailyView(date.toString(), challenge.startWord(date).toString(),
                scores.bestOf(date, player).orElse(null), board);
    }
}
