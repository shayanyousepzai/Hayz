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

-- Cloudflare Worker only: the per-minute window. The laptop server keeps it in memory, but a Worker
-- can run in several places at once, so the window lives in the database here.
CREATE TABLE IF NOT EXISTS minute_hits (
    device_id   INTEGER NOT NULL,
    at_ms       INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS minute_hits_device ON minute_hits (device_id, at_ms);
