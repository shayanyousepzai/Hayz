"""PROJECTX backend entry point.

Run locally (listens on 127.0.0.1 only):
    py -m uvicorn app.main:app --host 127.0.0.1 --port 8000 --no-server-header
"""

import sys

from fastapi import FastAPI

from app.api.health import router as health_router
from app.config import ConfigError, get_settings

try:
    settings = get_settings()  # check settings before the server accepts any request
except ConfigError as exc:
    print(exc, file=sys.stderr)
    raise SystemExit(1) from None

app = FastAPI(title="PROJECTX backend")
app.include_router(health_router, prefix="/v1")
