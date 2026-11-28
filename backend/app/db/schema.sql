-- PROJECTX backend database (architecture §8). No message text is ever stored here.
-- Times are UTC, ISO 8601 text.

CREATE TABLE IF NOT EXISTS devices (
    id          INTEGER PRIMARY KEY,
    name        TEXT    NOT NULL,
    token_hash  TEXT    NOT NULL UNIQUE,
    created_at  TEXT    NOT NULL,
    revoked_at  TEXT
);

CREATE TABLE IF NOT EXISTS pairing_codes (
    code_hash   TEXT    PRIMARY KEY,
    expires_at  TEXT    NOT NULL,
    attempts    INTEGER NOT NULL DEFAULT 0,
    used_at     TEXT
);

CREATE TABLE IF NOT EXISTS usage (
    device_id   INTEGER NOT NULL REFERENCES devices(id),
    day         TEXT    NOT NULL,
    count       INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (device_id, day)
);
