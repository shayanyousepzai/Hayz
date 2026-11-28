"""PROJECTX backend entry point.

Run locally (listens on 127.0.0.1 only):
    py -m uvicorn app.main:app --host 127.0.0.1 --port 8000 --no-server-header
"""

from fastapi import FastAPI

from app.api.health import router as health_router

app = FastAPI(title="PROJECTX backend")
app.include_router(health_router, prefix="/v1")
