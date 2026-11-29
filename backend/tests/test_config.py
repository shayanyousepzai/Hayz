import logging

import pytest

from app.config import ConfigError, load_settings

FAKE_KEY = "AIza-not-a-real-key-123456"


def write_env(tmp_path, text):
    path = tmp_path / ".env"
    path.write_text(text, encoding="utf-8")
    return path


def test_defaults_match_architecture_limits(tmp_path):
    s = load_settings(env_file=tmp_path / "missing.env")
    assert s.provider == "fake"
    assert s.gemini_api_key is None
    assert (s.requests_per_minute, s.requests_per_day) == (20, 200)
    assert s.max_message_chars == 4000
    assert (s.max_context_messages, s.max_context_chars) == (20, 12000)
    assert s.max_body_bytes == 64 * 1024
    assert s.max_actions == 3
    assert (s.provider_timeout_seconds, s.provider_retries) == (30, 1)
    assert (s.pairing_code_minutes, s.pairing_code_attempts) == (10, 5)


def test_env_file_values_are_used(tmp_path):
    env = write_env(tmp_path, "PA_REQUESTS_PER_MINUTE=5\nPA_MAX_ACTIONS=2\n")
    s = load_settings(env_file=env)
    assert s.requests_per_minute == 5
    assert s.max_actions == 2


def test_environment_variable_beats_env_file(tmp_path, monkeypatch):
    env = write_env(tmp_path, "PA_REQUESTS_PER_MINUTE=5\n")
    monkeypatch.setenv("PA_REQUESTS_PER_MINUTE", "7")
    assert load_settings(env_file=env).requests_per_minute == 7


def test_example_file_is_valid():
    from app.config import BACKEND_DIR

    s = load_settings(env_file=BACKEND_DIR / ".env.example")
    assert s.provider == "fake"


@pytest.mark.parametrize(
    "line, setting",
    [
        ("PA_REQUESTS_PER_MINUTE=0", "PA_REQUESTS_PER_MINUTE"),
        ("PA_REQUESTS_PER_MINUTE=lots", "PA_REQUESTS_PER_MINUTE"),
        ("PA_MAX_ACTIONS=4", "PA_MAX_ACTIONS"),
        ("PA_PROVIDER=claude", "PA_PROVIDER"),
        ("PA_PROVIDER_TIMEOUT_SECONDS=-1", "PA_PROVIDER_TIMEOUT_SECONDS"),
        ("PA_MAX_MESAGE_CHARS=10", "PA_MAX_MESAGE_CHARS"),  # misspelt name
    ],
)
def test_bad_values_stop_startup_with_clear_message(tmp_path, line, setting):
    env = write_env(tmp_path, line + "\n")
    with pytest.raises(ConfigError) as info:
        load_settings(env_file=env)
    assert setting in str(info.value)
    assert "PA_PA_" not in str(info.value)


def test_gemini_without_key_is_rejected(tmp_path):
    env = write_env(tmp_path, "PA_PROVIDER=gemini\nPA_GEMINI_API_KEY=\n")
    with pytest.raises(ConfigError, match="PA_GEMINI_API_KEY is empty"):
        load_settings(env_file=env)


def test_the_default_model_is_a_free_flash_model():
    assert load_settings(env_file=None).gemini_model == "gemini-3.5-flash-lite"


@pytest.mark.parametrize("model", ["", "models/x", "a b", "x:generateContent", "../v1", "X?key=1"])
def test_a_model_name_cannot_change_the_address(tmp_path, model):
    env = write_env(tmp_path, f"PA_GEMINI_MODEL={model}\n")
    with pytest.raises(ConfigError, match="PA_GEMINI_MODEL"):
        load_settings(env_file=env)


def test_inconsistent_limits_are_rejected(tmp_path):
    env = write_env(tmp_path, "PA_REQUESTS_PER_MINUTE=50\nPA_REQUESTS_PER_DAY=10\n")
    with pytest.raises(ConfigError, match="PA_REQUESTS_PER_DAY"):
        load_settings(env_file=env)


def test_api_key_is_masked_when_printed_or_logged(tmp_path, caplog):
    env = write_env(tmp_path, f"PA_PROVIDER=gemini\nPA_GEMINI_API_KEY={FAKE_KEY}\n")
    s = load_settings(env_file=env)
    assert s.gemini_api_key.get_secret_value() == FAKE_KEY
    with caplog.at_level(logging.INFO):
        logging.getLogger("test").info("settings: %s", s)
    for text in (str(s), repr(s), caplog.text, s.model_dump_json()):
        assert FAKE_KEY not in text


def test_error_message_never_contains_the_bad_value(tmp_path):
    env = write_env(tmp_path, f"PA_GEMINI_API_KEY={FAKE_KEY}\nPA_PROVIDER={FAKE_KEY}\n")
    with pytest.raises(ConfigError) as info:
        load_settings(env_file=env)
    assert FAKE_KEY not in str(info.value)


def test_dotenv_is_ignored_by_git():
    from app.config import BACKEND_DIR

    ignored = (BACKEND_DIR / ".gitignore").read_text(encoding="utf-8").splitlines()
    assert ".env" in ignored
