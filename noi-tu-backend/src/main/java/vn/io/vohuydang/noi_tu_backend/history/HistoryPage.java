package vn.io.vohuydang.noi_tu_backend.history;

import java.util.List;

/** Response of GET /api/me/history. {@code hasMore} tells the page whether to offer "load more". */
public record HistoryPage(List<HistoryItem> items, boolean hasMore) {
}
