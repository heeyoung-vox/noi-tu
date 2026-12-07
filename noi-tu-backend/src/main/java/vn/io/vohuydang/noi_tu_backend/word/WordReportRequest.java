package vn.io.vohuydang.noi_tu_backend.word;

/** Body of POST /api/words/reports. Length rules are checked in {@link WordReportService} after trimming. */
record WordReportRequest(String text, String note) {
}
