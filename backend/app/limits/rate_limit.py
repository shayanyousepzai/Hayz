"""Per-device request limits (architecture §6): PA_REQUESTS_PER_MINUTE and PA_REQUESTS_PER_DAY.

The per-minute window is kept in memory (one backend process, one phone). The daily count is
stored in the `usage` table so it survives a restart. Days are counted in UTC.
"""

import math
import sqlite3
import threading
import time
from collections import defaultdict, deque
from datetime import UTC, datetime, timedelta

from fastapi import Depends

from app.auth.dependencies import require_device
from app.auth.pairing import Device
from app.config import Settings, get_settings
from app.db.database import get_db
from app.errors import rate_limited


class MinuteWindow:
    """Sliding 60-second window of accepted request times per device."""

    def __init__(self, clock=time.monotonic):
        self._clock = clock
        self._hits: dict[int, deque[float]] = defaultdict(deque)
        self._lock = threading.Lock()

    def check_and_add(self, device_id: int, limit: int) -> int | None:
        """Record a request. Returns None if allowed, or seconds to wait if not."""
        now = self._clock()
        with self._lock:
            hits = self._hits[device_id]
            while hits and hits[0] <= now - 60:
                hits.popleft()
            if len(hits) >= limit:
                return max(1, math.ceil(hits[0] + 60 - now))
            hits.append(now)
            return None

    def undo(self, device_id: int) -> None:
        """Forget the most recent request, used when a later check refuses it."""
        with self._lock:
            if self._hits[device_id]:
                self._hits[device_id].pop()

    def reset(self) -> None:
        with self._lock:
            self._hits.clear()


minute_window = MinuteWindow()


def utc_now() -> datetime:
    return datetime.now(UTC)


def _count_today(conn: sqlite3.Connection, device_id: int, limit: int, now: datetime) -> int | None:
    """Add one to today's count. Returns None if allowed, or seconds until midnight UTC if not."""
    day = now.date().isoformat()
    with conn:
        conn.execute(
            "INSERT INTO usage (device_id, day, count) VALUES (?, ?, 0) ON CONFLICT(device_id, day) DO NOTHING",
            (device_id, day),
        )
        updated = conn.execute(
            "UPDATE usage SET count = count + 1 WHERE device_id = ? AND day = ? AND count < ?",
            (device_id, day, limit),
        )
    if updated.rowcount == 1:
        return None
    midnight = datetime.combine(now.date() + timedelta(days=1), datetime.min.time(), tzinfo=UTC)
    return max(1, math.ceil((midnight - now).total_seconds()))


def limited_device(
    device: Device = Depends(require_device),
    conn: sqlite3.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> Device:
    """Use instead of `require_device` on routes that cost something, such as chat.

    Order: token first (so strangers never touch the counters), then the minute window,
    then the daily count. A refused request is not counted.
    """
    wait = minute_window.check_and_add(device.id, settings.requests_per_minute)
    if wait is not None:
        raise rate_limited(wait)
    wait = _count_today(conn, device.id, settings.requests_per_day, utc_now())
    if wait is not None:
        minute_window.undo(device.id)
        raise rate_limited(wait)
    return device
