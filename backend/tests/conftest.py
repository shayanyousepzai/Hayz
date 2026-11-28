import os

import pytest
from fastapi import APIRouter, Depends
from fastapi.testclient import TestClient

from app.auth.dependencies import require_device
from app.limits.rate_limit import limited_device, minute_window
from app.config import get_settings, load_settings
from app.db.database import connect


@pytest.fixture(autouse=True)
def _clean_settings_env(monkeypatch):
    """Keep the developer's own PA_ environment variables out of every test."""
    for name in list(os.environ):
        if name.startswith("PA_"):
            monkeypatch.delenv(name)


@pytest.fixture(autouse=True)
def _reset_rate_limits():
    minute_window.reset()
    yield
    minute_window.reset()


@pytest.fixture
def settings(tmp_path, monkeypatch):
    """Default settings, but with a fresh database file for each test."""
    monkeypatch.setenv("PA_DATABASE_PATH", str(tmp_path / "test.db"))
    s = load_settings(env_file=None)
    get_settings.cache_clear()
    monkeypatch.setattr("app.config.get_settings", lambda: s)
    yield s
    get_settings.cache_clear()


@pytest.fixture
def db(settings):
    conn = connect(settings.database_path)
    yield conn
    conn.close()


_protected = APIRouter()


@_protected.get("/v1/test-protected")
def _protected_route(device=Depends(require_device)):
    return {"device_id": device.id}


@_protected.get("/v1/test-limited")
def _limited_route(device=Depends(limited_device)):
    return {"device_id": device.id}


@_protected.post("/v1/test-echo")
def _echo_route(payload: dict):
    return {"size": len(str(payload))}


@_protected.get("/v1/test-crash")
def _crash_route():
    raise RuntimeError("secret user text that must not leak")


@pytest.fixture
def client(settings):
    from app.main import app

    if not any(getattr(r, "path", "") == "/v1/test-protected" for r in app.routes):
        app.include_router(_protected)
    app.dependency_overrides[get_settings] = lambda: settings
    yield TestClient(app, raise_server_exceptions=False)
    app.dependency_overrides.clear()
