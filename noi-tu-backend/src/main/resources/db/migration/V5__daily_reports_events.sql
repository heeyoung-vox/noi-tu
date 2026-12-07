-- Daily challenge: a player's best chain length for each date (Vietnam date, decided by the server).
CREATE TABLE daily_scores (
    challenge_date  DATE         NOT NULL,
    player_id       UUID         NOT NULL REFERENCES players (id) ON DELETE CASCADE,
    best_length     INTEGER      NOT NULL,
    -- When the best length was reached: the tie-break (whoever got there first ranks higher).
    updated_at      TIMESTAMPTZ  NOT NULL,
    PRIMARY KEY (challenge_date, player_id)
);
CREATE INDEX daily_scores_player_id_idx ON daily_scores (player_id);
-- The leaderboard: one date, longest first.
CREATE INDEX daily_scores_leaderboard_idx ON daily_scores (challenge_date, best_length DESC, updated_at);

-- "This word is missing" reports from players. Nothing is added automatically: a person reviews them.
CREATE TABLE word_reports (
    id          UUID          PRIMARY KEY,
    player_id   UUID          NOT NULL REFERENCES players (id) ON DELETE CASCADE,
    -- Normalised (NFC, single spaces, lower case) so the same word reported twice is one row.
    text        VARCHAR(60)   NOT NULL,
    note        VARCHAR(200),
    created_at  TIMESTAMPTZ   NOT NULL,
    status      VARCHAR(10)   NOT NULL DEFAULT 'OPEN',
    -- The same player reporting the same word again is a no-op, even under a race.
    CONSTRAINT word_reports_player_text_key UNIQUE (player_id, text)
);
-- The daily limit counts a player's reports since midnight; the review queue lists OPEN reports oldest first.
CREATE INDEX word_reports_player_created_idx ON word_reports (player_id, created_at);
CREATE INDEX word_reports_status_created_idx ON word_reports (status, created_at);

-- Our own, tiny analytics. props is JSON text (never queried by key yet, so no jsonb).
CREATE TABLE events (
    id          UUID          PRIMARY KEY,
    -- Null for events with no player; SET NULL keeps the numbers when a player is deleted.
    player_id   UUID          REFERENCES players (id) ON DELETE SET NULL,
    name        VARCHAR(40)   NOT NULL,
    props       TEXT,
    created_at  TIMESTAMPTZ   NOT NULL
);
CREATE INDEX events_player_id_idx ON events (player_id);
CREATE INDEX events_name_created_idx ON events (name, created_at);
