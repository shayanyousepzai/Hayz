"""Chooses the provider from settings and adds the time limit and the one retry.

Never falls back to a different provider: if the chosen one fails, the phone is told,
and offline commands keep working (AI spec §6, threat model T-08).
"""

import asyncio
import logging
from typing import Any

from fastapi import Depends

from app.config import Settings, get_settings
from app.errors import ApiError
from app.providers.base import (
    ChatContext,
    ChatMessage,
    Provider,
    ProviderError,
    ProviderMisconfigured,
    ProviderResult,
    ProviderUnavailable,
)
from app.providers.fake import FakeProvider
from app.providers.gemini import GeminiProvider

log = logging.getLogger("projectx")

# A busy service often answers on the second try if given a moment.
RETRY_PAUSE_SECONDS = 1.5


def build_provider(settings: Settings) -> Provider:
    if settings.provider == "fake":
        return FakeProvider(settings.fake_behaviour)
    if settings.provider == "gemini":
        # Settings refuse to load with an empty key, so there is one here.
        return GeminiProvider(settings.gemini_api_key, settings.gemini_model, settings.provider_timeout_seconds)
    raise ProviderMisconfigured(f"Unknown provider: {settings.provider}")


class ProviderManager:
    def __init__(
        self,
        provider: Provider,
        timeout_seconds: float,
        retries: int,
        retry_pause_seconds: float = 0,
    ):
        self.provider = provider
        self.timeout_seconds = timeout_seconds
        self.retries = retries
        self.retry_pause_seconds = retry_pause_seconds

    @property
    def name(self) -> str:
        return self.provider.name

    async def generate(
        self,
        messages: list[ChatMessage],
        tools: list[dict[str, Any]],
        context: ChatContext,
    ) -> ProviderResult:
        attempt = 0
        while True:
            try:
                return await asyncio.wait_for(
                    self.provider.generate(messages, tools, context),
                    timeout=self.timeout_seconds,
                )
            except TimeoutError:
                error: ProviderError = ProviderUnavailable("timed out")
            except ProviderError as exc:
                error = exc
            except Exception as exc:  # a provider bug must not leak details
                log.error("provider %s crashed: %s", self.provider.name, type(exc).__name__)
                error = ProviderUnavailable("provider crashed")

            # The reason is our own fixed wording or a status number, never message text or a key.
            log.warning(
                "provider %s failed: %s (%s, attempt %d)", self.provider.name, error.code, error, attempt + 1
            )
            if not error.retryable or attempt >= self.retries:
                raise error
            attempt += 1
            await asyncio.sleep(self.retry_pause_seconds)


_manager: ProviderManager | None = None
_manager_settings: Settings | None = None


def get_provider_manager(settings: Settings = Depends(get_settings)) -> ProviderManager:
    """FastAPI dependency. One manager per settings object, so the fake's state lasts between requests."""
    global _manager, _manager_settings
    if _manager is None or _manager_settings is not settings:
        try:
            provider = build_provider(settings)
        except ProviderMisconfigured as exc:
            log.error("provider setup problem: %s", exc)
            raise ApiError(503, exc.code, exc.user_message) from None
        _manager = ProviderManager(
            provider, settings.provider_timeout_seconds, settings.provider_retries, RETRY_PAUSE_SECONDS
        )
        _manager_settings = settings
    return _manager
