"""POST /v1/chat: messages in, a reply and checked action suggestions out (architecture §5).

Nothing is stored and no message text is logged: only the request id, counts and outcome.
"""

import logging
import time
import uuid
from typing import Annotated, Any, Literal

from fastapi import APIRouter, Depends
from pydantic import AwareDatetime, BaseModel, BeforeValidator, ConfigDict, Field, StringConstraints, model_validator

from app.api.instructions import build_instructions
from app.api.models import StrictModel
from app.auth.pairing import Device
from app.config import Settings, get_settings
from app.errors import ApiError
from app.limits.rate_limit import limited_device
from app.providers.base import ChatContext, ChatMessage, ProviderError
from app.providers.provider_manager import ProviderManager, get_provider_manager
from app.tools.schemas import tool_definitions
from app.tools.validator import check_actions

router = APIRouter()
log = logging.getLogger("projectx")

# Hard ceiling on how many messages a request may carry; the context limits below trim further.
MAX_MESSAGES_IN_REQUEST = 100


def _text_only(value: Any) -> Any:
    if not isinstance(value, str):
        raise ValueError("must be text")
    return value


class MessageIn(StrictModel):
    role: Literal["user", "assistant"]
    text: Annotated[str, StringConstraints(strict=True, min_length=1)]


class ChatRequest(StrictModel):
    model_config = ConfigDict(
        extra="forbid",
        json_schema_extra={
            "examples": [
                {
                    "messages": [{"role": "user", "text": "Remind me at 6 to call home"}],
                    "client_time": "2026-11-28T17:00:00+05:30",
                    "request_id": "6f1c2b0e-8a4e-4d0b-9a63-2a7f8c2d1e55",
                }
            ]
        },
    )

    messages: list[MessageIn] = Field(min_length=1, max_length=MAX_MESSAGES_IN_REQUEST)
    client_time: Annotated[AwareDatetime, BeforeValidator(_text_only)]
    request_id: uuid.UUID

    @model_validator(mode="after")
    def _last_is_user(self):
        if self.messages[-1].role != "user":
            raise ValueError("the last message must be from the user")
        return self


class ActionOut(BaseModel):
    id: str
    tool: str
    args: dict[str, Any]


class ChatResponse(BaseModel):
    reply: str
    actions: list[ActionOut]
    provider: str


# Shown instead of a blank answer, when the AI gave no words and none of its actions passed the check.
NOTHING_USABLE = "I couldn't turn that into an action. Please say it again with the day and time."

_STATUS = {"provider_unavailable": 503, "provider_quota": 503, "provider_blocked": 422}


def trim_context(messages: list[MessageIn], max_messages: int, max_chars: int) -> list[ChatMessage]:
    """Keep the newest messages within both limits. The latest user message always stays."""
    kept: list[ChatMessage] = []
    total = 0
    for m in reversed(messages):
        if len(kept) >= max_messages or (kept and total + len(m.text) > max_chars):
            break
        kept.append(ChatMessage(m.role, m.text))
        total += len(m.text)
    return list(reversed(kept))


@router.post("/chat", response_model=ChatResponse)
async def chat(
    body: ChatRequest,
    device: Device = Depends(limited_device),
    settings: Settings = Depends(get_settings),
    manager: ProviderManager = Depends(get_provider_manager),
) -> ChatResponse:
    """Send the conversation to the AI. Actions in the reply are only suggestions: the phone asks first."""
    too_long = next((i for i, m in enumerate(body.messages) if len(m.text) > settings.max_message_chars), None)
    if too_long is not None:
        raise ApiError(400, "invalid_request", f"Message {too_long} is longer than {settings.max_message_chars} characters")

    started = time.monotonic()
    messages = trim_context(body.messages, settings.max_context_messages, settings.max_context_chars)
    client_time = body.client_time.isoformat()
    context = ChatContext(client_time=client_time, instructions=build_instructions(client_time))

    try:
        result = await manager.generate(messages, tool_definitions(), context)
    except ProviderError as exc:
        log.info("chat %s device=%s outcome=%s", body.request_id, device.id, exc.code)
        raise ApiError(_STATUS.get(exc.code, 503), exc.code, exc.user_message) from None

    checked = check_actions(result.tool_calls, body.client_time, settings.max_actions)
    log.info(
        "chat %s device=%s outcome=ok provider=%s sent=%d actions=%d dropped=%s ms=%d",
        body.request_id,
        device.id,
        result.provider,
        len(messages),
        len(checked.actions),
        ",".join(r.reason for r in checked.rejected) or "-",
        (time.monotonic() - started) * 1000,
    )
    return ChatResponse(
        reply=result.text or ("" if checked.actions else NOTHING_USABLE),
        actions=[ActionOut(id=a.id, tool=a.tool, args=a.args) for a in checked.actions],
        provider=result.provider,
    )
