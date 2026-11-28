"""Checks what the AI proposes before anything reaches the phone (threat model T-06, T-07).

Fail closed: anything unknown, malformed, out of range or in the past is dropped, and only
a reason code is kept (never the AI's text). The phone checks again and asks the owner.
"""

from dataclasses import dataclass
from datetime import datetime
from typing import Any

from pydantic import ValidationError

from app.providers.base import ToolCall
from app.tools.schemas import FUTURE_FIELDS, TOOLS


@dataclass(frozen=True)
class Action:
    id: str
    tool: str
    args: dict[str, Any]


@dataclass(frozen=True)
class Rejected:
    position: int  # 0-based place in the AI's list
    tool: str | None  # None when the name itself was unusable
    reason: str  # unknown_tool, invalid_args, past_time, too_many


@dataclass(frozen=True)
class CheckResult:
    actions: list[Action]
    rejected: list[Rejected]


def check_actions(calls: list[ToolCall], now: datetime, max_actions: int = 3) -> CheckResult:
    """Return the valid actions (at most `max_actions`, in order) and what was dropped.

    `now` is the phone's local time with its offset, so "in the future" means the owner's future.
    """
    if now.tzinfo is None:
        raise ValueError("now must include a UTC offset")
    actions: list[Action] = []
    rejected: list[Rejected] = []

    for position, call in enumerate(calls):
        name = call.tool if isinstance(call.tool, str) else None
        model = TOOLS.get(name) if name else None
        if model is None:
            rejected.append(Rejected(position, name if name in TOOLS else None, "unknown_tool"))
            continue
        if not isinstance(call.args, dict):
            rejected.append(Rejected(position, name, "invalid_args"))
            continue
        try:
            parsed = model.model_validate(call.args)
        except ValidationError:
            rejected.append(Rejected(position, name, "invalid_args"))
            continue
        if any(getattr(parsed, f) <= now for f in FUTURE_FIELDS.get(name, ())):
            rejected.append(Rejected(position, name, "past_time"))
            continue
        if len(actions) >= max_actions:
            rejected.append(Rejected(position, name, "too_many"))
            continue
        actions.append(Action(id=f"a{len(actions) + 1}", tool=name, args=parsed.model_dump(mode="json", exclude_none=True)))

    return CheckResult(actions=actions, rejected=rejected)
