"""The only actions the AI may propose in version 1 (AI spec §3).

No tool reads or deletes data or buys anything. Every field is strictly typed: "7" is not 7,
true is not 1, and unknown fields are refused. Times must carry a UTC offset.
"""

from typing import Annotated, Any

from pydantic import AwareDatetime, BaseModel, BeforeValidator, ConfigDict, Field, StringConstraints, model_validator


def Whole(low: int, high: int) -> Any:
    """A real integer (not "7", 7.5 or true) between low and high inclusive."""
    return Annotated[int, Field(strict=True, ge=low, le=high)]


def Text(max_length: int) -> Any:
    """Non-empty after trimming spaces, at most `max_length` characters (not bytes)."""
    return Annotated[str, StringConstraints(strict=True, strip_whitespace=True, min_length=1, max_length=max_length)]


def _iso_text_only(value: Any) -> Any:
    if not isinstance(value, str):
        raise ValueError("time must be ISO 8601 text with a UTC offset")
    return value


# ISO 8601 text with an offset, e.g. "2026-11-28T18:00:00+05:30". Numbers and naive times are refused.
# The description reaches the AI, which otherwise tends to leave the offset off.
IsoTime = Annotated[
    AwareDatetime,
    BeforeValidator(_iso_text_only),
    Field(description="ISO 8601 with the UTC offset, for example 2026-11-28T18:00:00+05:30"),
]


class ToolArgs(BaseModel):
    model_config = ConfigDict(extra="forbid", frozen=True)


class OpenApp(ToolArgs):
    """Open an app by name, or ask which one if unclear."""

    name: Text(60)


class SetAlarm(ToolArgs):
    """Set an alarm at a time of day."""

    hour: Whole(0, 23)
    minute: Whole(0, 59)
    label: Text(80) | None = None


class SetTimer(ToolArgs):
    """Start a countdown timer."""

    seconds: Whole(1, 86400)
    label: Text(80) | None = None


class CreateReminder(ToolArgs):
    """Remind the owner at a future moment."""

    text: Text(200)
    at: IsoTime


class CreateNote(ToolArgs):
    """Save a note."""

    text: Text(2000)


class OpenNavigation(ToolArgs):
    """Open the maps app with directions."""

    destination: Text(200)


class CreateCalendarEvent(ToolArgs):
    """Prepare a calendar event draft."""

    title: Text(200)
    start: IsoTime
    end: IsoTime
    location: Text(200) | None = None

    @model_validator(mode="after")
    def _order(self):
        if self.end <= self.start:
            raise ValueError("end must be after start")
        return self


class CallContact(ToolArgs):
    """Call someone by name. The phone looks up the number and asks first."""

    name: Text(80)


class SendSms(ToolArgs):
    """Text someone by name. The phone reads it back and asks first."""

    name: Text(80)
    body: Text(500)


class WhatsappMessage(ToolArgs):
    """Open a WhatsApp chat with the message ready. The owner taps Send."""

    name: Text(80)
    body: Text(1000)


TOOLS: dict[str, type[ToolArgs]] = {
    "open_app": OpenApp,
    "set_alarm": SetAlarm,
    "set_timer": SetTimer,
    "create_reminder": CreateReminder,
    "create_note": CreateNote,
    "open_navigation": OpenNavigation,
    "create_calendar_event": CreateCalendarEvent,
    "call_contact": CallContact,
    "send_sms": SendSms,
    "whatsapp_message": WhatsappMessage,
}

# Fields that must be in the future, checked against the phone's clock.
FUTURE_FIELDS: dict[str, tuple[str, ...]] = {
    "create_reminder": ("at",),
    "create_calendar_event": ("start",),
}


def tool_definitions() -> list[dict[str, Any]]:
    """Name, description and JSON schema of each tool, in the form AI services expect."""
    return [
        {"name": name, "description": (model.__doc__ or "").strip(), "parameters": model.model_json_schema()}
        for name, model in TOOLS.items()
    ]
