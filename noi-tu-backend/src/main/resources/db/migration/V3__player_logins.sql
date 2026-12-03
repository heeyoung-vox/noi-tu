-- A way to sign in to a player: "this Google account is this player".
-- The primary key makes the database refuse to attach one provider account to two players.
CREATE TABLE player_logins (
    provider    VARCHAR(20)   NOT NULL,
    -- The provider's permanent id for the account (Google's "sub"). Names and emails can change; this can't.
    subject     VARCHAR(255)  NOT NULL,
    player_id   UUID          NOT NULL REFERENCES players (id) ON DELETE CASCADE,
    created_at  TIMESTAMPTZ   NOT NULL,
    PRIMARY KEY (provider, subject)
);
CREATE INDEX player_logins_player_id_idx ON player_logins (player_id);
