"""What every AI provider looks like to the rest of the backend (AI spec §6).

Chat code talks only to `ProviderManager`; it never names Gemini or any other service.
"""

from abc import ABC, abstractmethod
from dataclasses import dataclass, field
from typing import Any, Literal


@dataclass(frozen=True)
class Photo:
    """A photo sent with the newest message, to ask the AI about it. Never stored or logged."""

    mime_type: Literal["image/jpeg", "image/png", "image/webp"]
    data: bytes = field(repr=False)


@dataclass(frozen=True)
class ChatMessage:
    role: Literal["user", "assistant"]
    text: str
    photo: Photo | None = field(default=None, repr=False)


@dataclass(frozen=True)
class ToolCall:
    """A proposed action. Untrusted until the tool validator (next step) checks it."""

    tool: str
    args: dict[str, Any] = field(default_factory=dict)


@dataclass(frozen=True)
class ChatContext:
    client_time: str  # the phone's local time, ISO 8601 with offset
    instructions: str = ""  # behaviour rules sent as the system prompt (AI spec §2)


@dataclass(frozen=True)
class ProviderResult:
    text: str
    tool_calls: list[ToolCall]
    provider: str


class ProviderError(Exception):
    """Base for provider failures. `code` is the API error code the phone receives."""

    code = "provider_unavailable"
    retryable = False
    user_message = "The AI isn't answering. Retry?"


class ProviderUnavailable(ProviderError):
    """Timeout, network error or the service is down. Worth one retry."""

    retryable = True


class ProviderQuota(ProviderError):
    code = "provider_quota"
    user_message = "Free limit reached. Try later. Offline commands still work."


class ProviderBlocked(ProviderError):
    code = "provider_blocked"
    user_message = "I can't help with that one."


class ProviderMisconfigured(ProviderError):
    """Bad key, unknown provider name or a provider that is not built yet."""

    user_message = "AI isn't set up correctly. Check the backend."


class Provider(ABC):
    name: str

    @abstractmethod
    async def generate(
        self,
        messages: list[ChatMessage],
        tools: list[dict[str, Any]],
        context: ChatContext,
    ) -> ProviderResult:
        """Return a reply and proposed actions, or raise a ProviderError."""
