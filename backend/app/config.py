"""Backend settings, read from environment variables or the `backend/.env` file.

Every setting starts with `PA_`. Defaults match docs/05-ARCHITECTURE.md §6.
Secrets use `SecretStr`, so printing or logging the settings shows `**********`.
"""

from functools import lru_cache
from pathlib import Path
from typing import Literal

from pydantic import Field, SecretStr, ValidationError, model_validator
from pydantic_settings import BaseSettings, SettingsConfigDict

BACKEND_DIR = Path(__file__).resolve().parent.parent
DEFAULT_ENV_FILE = BACKEND_DIR / ".env"


class ConfigError(Exception):
    """Settings are missing or invalid. The message never contains the bad value."""


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_prefix="PA_",
        env_file_encoding="utf-8",
        extra="forbid",  # a misspelt PA_ setting in .env stops startup instead of being ignored
        frozen=True,
    )

    # Provider
    provider: Literal["fake", "gemini"] = "fake"
    fake_behaviour: Literal["reply", "action", "timeout", "down", "quota", "blocked", "flaky"] = "reply"
    gemini_api_key: SecretStr | None = None
    # A current free-tier Flash model (Q-08). Flash-Lite because it answered in about a second when
    # tried on 2026-11-29, while 3.8 Flash was overloaded and 3.6 Flash took half a minute.
    # It becomes part of the web address, so keep it plain.
    gemini_model: str = Field("gemini-3.5-flash-lite", pattern=r"^gemini-[a-z0-9.-]+$", max_length=60)
    provider_timeout_seconds: float = Field(30, gt=0, le=120)
    provider_retries: int = Field(1, ge=0, le=3)

    # Storage
    database_path: Path = BACKEND_DIR / "projectx.db"

    # Rate limits, per device
    requests_per_minute: int = Field(20, gt=0)
    requests_per_day: int = Field(200, gt=0)

    # Request size
    max_message_chars: int = Field(4000, gt=0)
    max_context_messages: int = Field(20, gt=0)
    max_context_chars: int = Field(12000, gt=0)
    max_body_bytes: int = Field(64 * 1024, gt=0)
    # A chat request may carry one photo (D-061), so /v1/chat alone takes larger bodies.
    max_photo_bytes: int = Field(1024 * 1024, gt=0, le=4 * 1024 * 1024)
    max_chat_body_bytes: int = Field(1536 * 1024, gt=0, le=6 * 1024 * 1024)
    max_actions: int = Field(3, gt=0, le=3)  # D-026: never more than 3

    # Pairing
    pairing_code_minutes: int = Field(10, gt=0, le=60)
    pairing_code_attempts: int = Field(5, gt=0, le=10)

    @model_validator(mode="after")
    def _check_combinations(self) -> "Settings":
        if self.provider == "gemini" and not self._has_gemini_key():
            raise ValueError("PA_PROVIDER is 'gemini' but PA_GEMINI_API_KEY is empty")
        if self.requests_per_day < self.requests_per_minute:
            raise ValueError("PA_REQUESTS_PER_DAY must be at least PA_REQUESTS_PER_MINUTE")
        if self.max_chat_body_bytes < self.max_body_bytes:
            raise ValueError("PA_MAX_CHAT_BODY_BYTES must be at least PA_MAX_BODY_BYTES")
        if self.max_context_chars < self.max_message_chars:
            raise ValueError("PA_MAX_CONTEXT_CHARS must be at least PA_MAX_MESSAGE_CHARS")
        return self

    def _has_gemini_key(self) -> bool:
        return self.gemini_api_key is not None and self.gemini_api_key.get_secret_value().strip() != ""


def load_settings(env_file: Path | None = DEFAULT_ENV_FILE) -> Settings:
    """Read and check settings. Raises ConfigError with a readable message on any problem."""
    try:
        return Settings(_env_file=env_file)
    except ValidationError as exc:
        problems = []
        for err in exc.errors(include_input=False, include_url=False):
            field = ".".join(str(part) for part in err["loc"]).upper()
            if not field:
                problems.append(f"  - {err['msg'].removeprefix('Value error, ')}")
                continue
            name = field if field.startswith("PA_") else f"PA_{field}"
            message = "unknown setting (check the spelling)" if err["type"] == "extra_forbidden" else err["msg"]
            problems.append(f"  - {name}: {message}")
        raise ConfigError("Backend settings are invalid:\n" + "\n".join(problems)) from None


@lru_cache
def get_settings() -> Settings:
    return load_settings()
