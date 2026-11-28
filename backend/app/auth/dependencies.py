"""`require_device`: put it on any route that only your paired phone may call."""

import sqlite3

from fastapi import Depends
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer

from app.auth.pairing import Device, device_for_token
from app.db.database import get_db
from app.errors import unauthorized

_bearer = HTTPBearer(auto_error=False)


def require_device(
    credentials: HTTPAuthorizationCredentials | None = Depends(_bearer),
    conn: sqlite3.Connection = Depends(get_db),
) -> Device:
    if credentials is None or credentials.scheme.lower() != "bearer" or not credentials.credentials:
        raise unauthorized()
    device = device_for_token(conn, credentials.credentials)
    if device is None:
        raise unauthorized()
    return device
