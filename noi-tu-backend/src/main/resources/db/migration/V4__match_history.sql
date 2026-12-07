-- Quick-match rating lives on the player: Elo, everyone starts at 1000. rated_games lets the leaderboard skip
-- people who never played a rated game.
ALTER TABLE players ADD COLUMN rating      INTEGER NOT NULL DEFAULT 1000;
ALTER TABLE players ADD COLUMN rated_games INTEGER NOT NULL DEFAULT 0;
-- The leaderboard sorts by rating, highest first.
CREATE INDEX players_rating_idx ON players (rating DESC);

-- One row per finished game. A bot is not a player, so a game against the bot has one game_players row.
CREATE TABLE games (
    id                UUID         PRIMARY KEY,
    mode              VARCHAR(10)  NOT NULL,
    started_at        TIMESTAMPTZ  NOT NULL,
    ended_at          TIMESTAMPTZ  NOT NULL,
    words             INTEGER      NOT NULL,
    -- Null when the bot won. SET NULL (not CASCADE): deleting a player must not delete the other player's history.
    winner_player_id  UUID         REFERENCES players (id) ON DELETE SET NULL
);
CREATE INDEX games_winner_player_id_idx ON games (winner_player_id);

-- Who played each game and how it went for them.
CREATE TABLE game_players (
    game_id        UUID         NOT NULL REFERENCES games (id) ON DELETE CASCADE,
    player_id      UUID         NOT NULL REFERENCES players (id) ON DELETE CASCADE,
    result         VARCHAR(4)   NOT NULL,
    -- Only quick matches between two people change the rating; null otherwise.
    rating_change  INTEGER,
    -- Copied from games.ended_at so "my newest games" is one index scan, with no join before the sort.
    ended_at       TIMESTAMPTZ  NOT NULL,
    PRIMARY KEY (game_id, player_id)
);
CREATE INDEX game_players_player_ended_idx ON game_players (player_id, ended_at DESC);
