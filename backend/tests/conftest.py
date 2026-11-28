import os

import pytest


@pytest.fixture(autouse=True)
def _clean_settings_env(monkeypatch):
    """Keep the developer's own PA_ environment variables out of every test."""
    for name in list(os.environ):
        if name.startswith("PA_"):
            monkeypatch.delenv(name)
