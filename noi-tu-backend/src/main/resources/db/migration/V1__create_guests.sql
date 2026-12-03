CREATE TABLE guests (
    id          UUID         PRIMARY KEY,
    nickname    VARCHAR(20)  NOT NULL,
    -- SHA-256 of the guest's token. The token itself is never stored.
    token_hash  BYTEA        NOT NULL UNIQUE,
    created_at  TIMESTAMPTZ  NOT NULL
);
