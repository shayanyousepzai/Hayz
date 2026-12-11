"""A pretend AI for free, offline, repeatable tests (D-020).

Pick how it behaves with PA_FAKE_BEHAVIOUR in `.env`:

    reply      answers "Fake reply: <your last message>"          (default)
    action     also proposes one 5-minute timer
    timeout    never answers, so the time limit kicks in
    down       fails as if the service were unreachable
    quota      fails as if the free limit were used up
    blocked    fails as if a safety filter refused the message
    flaky      fails once as "down", then works (shows the one retry)
"""

import asyncio
from typing import Any, Literal

from app.providers.base import (
    ChatContext,
    ChatMessage,
    Provider,
    ProviderBlocked,
    ProviderQuota,
    ProviderResult,
    ProviderUnavailable,
    ToolCall,
)

FakeBehaviour = Literal["reply", "action", "timeout", "down", "quota", "blocked", "flaky"]


class FakeProvider(Provider):
    name = "fake"

    def __init__(self, behaviour: FakeBehaviour = "reply"):
        self.behaviour = behaviour
        self.calls = 0

    async def generate(
        self,
        messages: list[ChatMessage],
        tools: list[dict[str, Any]],
        context: ChatContext,
    ) -> ProviderResult:
        self.calls += 1
        b = self.behaviour
        if b == "timeout":
            await asyncio.sleep(3600)
        if b == "down" or (b == "flaky" and self.calls == 1):
            raise ProviderUnavailable
        if b == "quota":
            raise ProviderQuota
        if b == "blocked":
            raise ProviderBlocked

        newest = next((m for m in reversed(messages) if m.role == "user"), None)
        last = newest.text if newest else ""
        seen = f" (photo, {len(newest.photo.data)} bytes)" if newest and newest.photo else ""
        actions = [ToolCall("set_timer", {"seconds": 300, "label": "Fake timer"})] if b == "action" else []
        return ProviderResult(text=f"Fake reply: {last[:200]}{seen}", tool_calls=actions, provider=self.name)
