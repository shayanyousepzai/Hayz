"""Pairing codes, device tokens and revoking (architecture §7, threat model T-03 to T-05)."""

import sqlite3
from dataclasses import dataclass
from datetime import UTC, datetime, timedelta

from app.auth.tokens import (
    hash_secret,
    new_device_token,
    new_pairing_code,
    normalise_code,
    same_hash,
)
from app.config import Settings


class PairingError(Exception):
    """The code is wrong, expired, used up or out of attempts. Deliberately one vague reason."""


@dataclass(frozen=True)
class Device:
    id: int
    name: str
    created_at: str
    revoked_at: str | None


def utc_now() -> datetime:
    return datetime.now(UTC)


def _iso(moment: datetime) -> str:
    return moment.astimezone(UTC).isoformat(timespec="seconds")


def create_pairing_code(conn: sqlite3.Connection, settings: Settings, now: datetime | None = None) -> tuple[str, datetime]:
    """Make a new one-time code. Any older unused code stops working (one active code at a time)."""
    now = now or utc_now()
    code = new_pairing_code()
    expires = now + timedelta(minutes=settings.pairing_code_minutes)
    with conn:
        conn.execute("DELETE FROM pairing_codes WHERE used_at IS NULL")
        conn.execute(
            "INSERT INTO pairing_codes (code_hash, expires_at) VALUES (?, ?)",
            (hash_secret(code), _iso(expires)),
        )
    return code, expires


def redeem_pairing_code(
    conn: sqlite3.Connection,
    settings: Settings,
    code: str,
    device_name: str,
    now: datetime | None = None,
) -> str:
    """Swap a valid code for a new device token. Returns the token; only its hash is stored.

    Every wrong guess counts against the one active code, so after the attempt limit
    even the right code stops working.
    """
    now = now or utc_now()
    with conn:
        row = conn.execute(
            "SELECT code_hash, expires_at, attempts FROM pairing_codes WHERE used_at IS NULL"
        ).fetchone()
        if row is None:
            raise PairingError
        if row["attempts"] >= settings.pairing_code_attempts or datetime.fromisoformat(row["expires_at"]) <= now:
            raise PairingError
        wrong = not same_hash(row["code_hash"], hash_secret(normalise_code(code)))
        if wrong:
            conn.execute(
                "UPDATE pairing_codes SET attempts = attempts + 1 WHERE code_hash = ?",
                (row["code_hash"],),
            )
    if wrong:
        # Raised after the `with` block commits, so the failed attempt is really counted.
        raise PairingError

    with conn:
        token = new_device_token()
        stamp = _iso(now)
        claimed = conn.execute(
            "UPDATE pairing_codes SET used_at = ? WHERE code_hash = ? AND used_at IS NULL",
            (stamp, row["code_hash"]),
        )
        if claimed.rowcount != 1:  # another request used it a moment ago
            raise PairingError
        # D-027: one paired device. Pairing a new one signs the old one out.
        conn.execute("UPDATE devices SET revoked_at = ? WHERE revoked_at IS NULL", (stamp,))
        conn.execute(
            "INSERT INTO devices (name, token_hash, created_at) VALUES (?, ?, ?)",
            (device_name, hash_secret(token), stamp),
        )
    return token


def device_for_token(conn: sqlite3.Connection, token: str) -> Device | None:
    """The active device that owns this token, or None."""
    row = conn.execute(
        "SELECT id, name, created_at, revoked_at FROM devices WHERE token_hash = ? AND revoked_at IS NULL",
        (hash_secret(token),),
    ).fetchone()
    return Device(**dict(row)) if row else None


def revoke_device(conn: sqlite3.Connection, device_id: int, now: datetime | None = None) -> bool:
    """Revoke one device. Returns False if it does not exist or was already revoked."""
    with conn:
        cur = conn.execute(
            "UPDATE devices SET revoked_at = ? WHERE id = ? AND revoked_at IS NULL",
            (_iso(now or utc_now()), device_id),
        )
    return cur.rowcount == 1


def list_devices(conn: sqlite3.Connection) -> list[Device]:
    rows = conn.execute("SELECT id, name, created_at, revoked_at FROM devices ORDER BY id").fetchall()
    return [Device(**dict(r)) for r in rows]
