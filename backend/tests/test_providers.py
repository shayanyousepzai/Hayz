import asyncio
import pathlib

import pytest

from app.config import load_settings
from app.providers.base import (
    ChatContext,
    ChatMessage,
    Provider,
    ProviderBlocked,
    ProviderMisconfigured,
    ProviderQuota,
    ProviderResult,
    ProviderUnavailable,
)
from app.providers import provider_manager
from app.providers.fake import FakeProvider
from app.providers.gemini import GeminiProvider
from app.providers.provider_manager import ProviderManager, build_provider

MESSAGES = [ChatMessage("user", "hello"), ChatMessage("assistant", "hi"), ChatMessage("user", "set a timer")]
CONTEXT = ChatContext(client_time="2026-11-28T17:00:00+05:30")


def run(manager):
    return asyncio.run(manager.generate(MESSAGES, [], CONTEXT))


def manager_for(behaviour, timeout=1.0, retries=1):
    return ProviderManager(FakeProvider(behaviour), timeout_seconds=timeout, retries=retries)


def test_fake_reply_answers_last_user_message():
    result = run(manager_for("reply"))
    assert result == ProviderResult(text="Fake reply: set a timer", tool_calls=[], provider="fake")


def test_fake_action_proposes_one_timer():
    result = run(manager_for("action"))
    assert [(c.tool, c.args["seconds"]) for c in result.tool_calls] == [("set_timer", 300)]


def test_timeout_becomes_unavailable_after_one_retry():
    manager = manager_for("timeout", timeout=0.05)
    with pytest.raises(ProviderUnavailable):
        run(manager)
    assert manager.provider.calls == 2  # first try + one retry


def test_down_is_retried_once_then_reported():
    manager = manager_for("down")
    with pytest.raises(ProviderUnavailable) as info:
        run(manager)
    assert info.value.code == "provider_unavailable"
    assert manager.provider.calls == 2


def test_flaky_succeeds_on_the_retry():
    manager = manager_for("flaky")
    assert run(manager).text.startswith("Fake reply")
    assert manager.provider.calls == 2


def test_a_retry_waits_a_moment_first(monkeypatch):
    waits = []

    async def pretend_sleep(seconds):
        waits.append(seconds)

    monkeypatch.setattr(provider_manager.asyncio, "sleep", pretend_sleep)
    manager = ProviderManager(FakeProvider("flaky"), timeout_seconds=1, retries=1, retry_pause_seconds=1.5)
    assert run(manager).text.startswith("Fake reply")
    assert waits == [1.5]


def test_the_running_server_pauses_before_retrying():
    manager = provider_manager.get_provider_manager(load_settings(env_file=None))
    assert 0 < manager.retry_pause_seconds <= 3


def test_retry_can_be_turned_off():
    manager = manager_for("flaky", retries=0)
    with pytest.raises(ProviderUnavailable):
        run(manager)
    assert manager.provider.calls == 1


@pytest.mark.parametrize("behaviour, error, code", [("quota", ProviderQuota, "provider_quota"), ("blocked", ProviderBlocked, "provider_blocked")])
def test_quota_and_blocked_are_not_retried(behaviour, error, code):
    manager = manager_for(behaviour)
    with pytest.raises(error) as info:
        run(manager)
    assert info.value.code == code
    assert manager.provider.calls == 1


def test_provider_crash_is_hidden_and_logged_by_type_only(caplog):
    class Broken(Provider):
        name = "broken"

        async def generate(self, messages, tools, context):
            raise ValueError("secret prompt text")

    with pytest.raises(ProviderUnavailable):
        run(ProviderManager(Broken(), timeout_seconds=1, retries=0))
    assert "ValueError" in caplog.text
    assert "secret prompt text" not in caplog.text


def test_settings_pick_the_fake_and_its_behaviour(tmp_path):
    env = tmp_path / ".env"
    env.write_text("PA_FAKE_BEHAVIOUR=quota\n", encoding="utf-8")
    provider = build_provider(load_settings(env_file=env))
    assert isinstance(provider, FakeProvider) and provider.behaviour == "quota"


def test_settings_pick_gemini_and_its_model(tmp_path):
    env = tmp_path / ".env"
    env.write_text("PA_PROVIDER=gemini\nPA_GEMINI_API_KEY=x\nPA_GEMINI_MODEL=gemini-3.5-flash-lite\n",
                   encoding="utf-8")
    provider = build_provider(load_settings(env_file=env))
    assert isinstance(provider, GeminiProvider) and provider.model == "gemini-3.5-flash-lite"


def test_unknown_provider_is_refused(tmp_path):
    settings = load_settings(env_file=None).model_copy(update={"provider": "openai"})
    with pytest.raises(ProviderMisconfigured):
        build_provider(settings)


def test_unknown_fake_behaviour_stops_startup(tmp_path):
    from app.config import ConfigError

    env = tmp_path / ".env"
    env.write_text("PA_FAKE_BEHAVIOUR=chaos\n", encoding="utf-8")
    with pytest.raises(ConfigError, match="PA_FAKE_BEHAVIOUR"):
        load_settings(env_file=env)


def test_only_the_provider_layer_names_a_provider():
    """Roadmap rule: code outside app/providers never mentions a specific AI service."""
    app_dir = pathlib.Path(__file__).resolve().parent.parent / "app"
    for path in app_dir.rglob("*.py"):
        if path.parent.name in ("providers",) or path.name == "config.py":
            continue
        text = path.read_text(encoding="utf-8").lower()
        for name in ("gemini", "anthropic", "openai", "ollama", "fakeprovider"):
            assert name not in text, f"{path.name} mentions {name}"
