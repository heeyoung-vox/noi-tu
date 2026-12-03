-- A guest is now just a player with no login attached. Logins (Google, Facebook, TikTok) come later.
ALTER TABLE guests RENAME TO players;
ALTER TABLE players RENAME CONSTRAINT guests_pkey TO players_pkey;

-- One row per signed-in device, so a player can be signed in on a phone and a laptop at once.
CREATE TABLE player_tokens (
    -- Hex SHA-256 of the token. The token itself is never stored.
    token_hash  VARCHAR(64)  PRIMARY KEY,
    player_id   UUID         NOT NULL REFERENCES players (id) ON DELETE CASCADE,
    created_at  TIMESTAMPTZ  NOT NULL
);
CREATE INDEX player_tokens_player_id_idx ON player_tokens (player_id);

-- Existing guests keep working: their token moves to the new table.
INSERT INTO player_tokens (token_hash, player_id, created_at)
SELECT encode(token_hash, 'hex'), id, created_at FROM players;

ALTER TABLE players DROP COLUMN token_hash;
