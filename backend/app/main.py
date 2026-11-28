"""PROJECTX backend entry point.

Run locally (listens on 127.0.0.1 only):
    py -m uvicorn app.main:app --host 127.0.0.1 --port 8000 --no-server-header
"""

import logging
import sys

from fastapi import FastAPI

from app.api.chat import router as chat_router
from app.api.health import router as health_router
from app.api.pairing import router as pairing_router
from app.config import ConfigError, get_settings
from app.errors import CatchAllMiddleware, install_error_handlers
from app.limits.body_size import BodySizeLimitMiddleware

try:
    settings = get_settings()  # check settings before the server accepts any request
except ConfigError as exc:
    print(exc, file=sys.stderr)
    raise SystemExit(1) from None

# Our own log lines (ids, counts and outcomes only; never message text).
logging.basicConfig(level=logging.WARNING, format="%(levelname)s:     %(name)s %(message)s")
logging.getLogger("projectx").setLevel(logging.INFO)

app = FastAPI(title="PROJECTX backend")
install_error_handlers(app)
# Added last = runs first: crashes are caught outermost, then oversized bodies are refused.
app.add_middleware(BodySizeLimitMiddleware)
app.add_middleware(CatchAllMiddleware)
app.include_router(health_router, prefix="/v1")
app.include_router(pairing_router, prefix="/v1")
app.include_router(chat_router, prefix="/v1")
