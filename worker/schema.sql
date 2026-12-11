-- PROJECTX backend database (architecture §8). No message text is ever stored here.
-- Times are UTC, ISO 8601 text.

CREATE TABLE IF NOT EXISTS devices (
    id          INTEGER PRIMARY KEY,
    name        TEXT    NOT NULL,
    token_hash  TEXT    NOT NULL UNIQUE,
    created_at  TEXT    NOT NULL,
    revoked_at  TEXT,
    user_uid    TEXT    -- Cloudflare server only: the signed-in person; empty for the owner's paired phone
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

-- Signed-in people (D-066): Google or email accounts, checked with Firebase. Only the Firebase id,
-- the email address and how they signed in are kept; never a password.
CREATE TABLE IF NOT EXISTS users (
    uid           TEXT    PRIMARY KEY,
    email         TEXT,
    provider      TEXT    NOT NULL,
    created_at    TEXT    NOT NULL,
    last_seen_at  TEXT    NOT NULL,
    blocked       INTEGER NOT NULL DEFAULT 0
);

-- Chats a day for everyone together, so the free Gemini allowance is never used up (D-066).
CREATE TABLE IF NOT EXISTS total_usage (
    day     TEXT    PRIMARY KEY,
    count   INTEGER NOT NULL DEFAULT 0
);
