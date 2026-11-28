"""SQLite access with Python's built-in sqlite3 (D-032). Always use `?` placeholders, never f-strings."""

import sqlite3
from collections.abc import Iterator
from pathlib import Path

from fastapi import Depends

from app.config import Settings, get_settings

SCHEMA_PATH = Path(__file__).with_name("schema.sql")


def connect(path: Path | str) -> sqlite3.Connection:
    """Open the database, creating the tables if they do not exist yet."""
    conn = sqlite3.connect(path, check_same_thread=False)
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA foreign_keys = ON")
    conn.executescript(SCHEMA_PATH.read_text(encoding="utf-8"))
    return conn


def get_db(settings: Settings = Depends(get_settings)) -> Iterator[sqlite3.Connection]:
    """FastAPI dependency: one connection per request, closed afterwards."""
    conn = connect(settings.database_path)
    try:
        yield conn
    finally:
        conn.close()
