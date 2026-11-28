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

log = logging.getLogger("projectx")


def build_provider(settings: Settings) -> Provider:
    if settings.provider == "fake":
        return FakeProvider(settings.fake_behaviour)
    if settings.provider == "gemini":
        # Built in Part 3 of the roadmap. Until then this is a setup error, not a silent fallback.
        raise ProviderMisconfigured("Gemini provider is not built yet")
    raise ProviderMisconfigured(f"Unknown provider: {settings.provider}")


class ProviderManager:
    def __init__(self, provider: Provider, timeout_seconds: float, retries: int):
        self.provider = provider
        self.timeout_seconds = timeout_seconds
        self.retries = retries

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

            log.warning("provider %s failed: %s (attempt %d)", self.provider.name, error.code, attempt + 1)
            if not error.retryable or attempt >= self.retries:
                raise error
            attempt += 1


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
        _manager = ProviderManager(provider, settings.provider_timeout_seconds, settings.provider_retries)
        _manager_settings = settings
    return _manager
