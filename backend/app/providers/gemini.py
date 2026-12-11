"""Google's Gemini, through its `generateContent` REST address (AI spec §6, D-020).

`generateContent` keeps no conversation at Google's end: every request carries the whole context,
which the phone owns (D-019). The key travels in a header, never in the address, and nothing here
logs or repeats the key, the messages or Google's reply.

Field names: https://ai.google.dev/api/generate-content (checked 2026-11-29).
"""

import base64
from typing import Any

import httpx
from pydantic import SecretStr

from app.providers.base import (
    ChatContext,
    ChatMessage,
    Provider,
    ProviderBlocked,
    ProviderMisconfigured,
    ProviderQuota,
    ProviderResult,
    ProviderUnavailable,
    ToolCall,
)

API = "https://generativelanguage.googleapis.com/v1beta/models/"

# Room for the model's thinking as well as its answer: both count against this limit.
MAX_OUTPUT_TOKENS = 4096

# The reply was withheld on safety or content grounds.
_REFUSALS = {"SAFETY", "BLOCKLIST", "PROHIBITED_CONTENT", "SPII", "RECITATION"}

# A wrong key, model name, region or request: someone has to fix the setup, so no retry.
_SETUP_STATUSES = {400, 401, 403, 404}


class GeminiProvider(Provider):
    name = "gemini"

    def __init__(
        self,
        api_key: SecretStr,
        model: str,
        timeout_seconds: float,
        transport: httpx.AsyncBaseTransport | None = None,
    ):
        self._key = api_key
        self.model = model
        self.timeout_seconds = timeout_seconds
        self._transport = transport  # tests put a pretend Google here

    async def generate(
        self,
        messages: list[ChatMessage],
        tools: list[dict[str, Any]],
        context: ChatContext,
    ) -> ProviderResult:
        try:
            async with httpx.AsyncClient(transport=self._transport, timeout=self.timeout_seconds) as client:
                response = await client.post(
                    f"{API}{self.model}:generateContent",
                    headers={"x-goog-api-key": self._key.get_secret_value()},
                    json=self._request(messages, tools, context),
                )
        except httpx.HTTPError as exc:
            raise ProviderUnavailable(type(exc).__name__) from None

        if response.status_code == 429:
            raise ProviderQuota("the free limit is used up")
        if response.status_code in _SETUP_STATUSES:
            raise ProviderMisconfigured(f"Gemini refused the request (HTTP {response.status_code})")
        if response.status_code != 200:
            raise ProviderUnavailable(f"HTTP {response.status_code}")
        try:
            body = response.json()
        except ValueError:
            raise ProviderUnavailable("the answer was not JSON") from None
        return self._result(body)

    def _request(
        self,
        messages: list[ChatMessage],
        tools: list[dict[str, Any]],
        context: ChatContext,
    ) -> dict[str, Any]:
        # Trimming old messages can leave the assistant speaking first, which Gemini does not expect.
        start = next((i for i, m in enumerate(messages) if m.role == "user"), len(messages))
        settings: dict[str, Any] = {"maxOutputTokens": MAX_OUTPUT_TOKENS}
        if not self.model.startswith("gemini-2"):
            # Little thinking keeps replies quick: the phone stops waiting after 30 seconds.
            settings["thinkingConfig"] = {"thinkingLevel": "low"}
        request: dict[str, Any] = {
            "contents": [
                {"role": "model" if m.role == "assistant" else "user", "parts": _parts(m)}
                for m in messages[start:]
            ],
            "generationConfig": settings,
        }
        if context.instructions:
            request["systemInstruction"] = {"parts": [{"text": context.instructions}]}
        if tools:
            declarations = [
                {"name": t["name"], "description": t["description"], "parametersJsonSchema": t["parameters"]}
                for t in tools
            ]
            request["tools"] = [{"functionDeclarations": declarations}]
        return request

    def _result(self, body: Any) -> ProviderResult:
        """Read Google's answer. It is outside data, so nothing about its shape is assumed."""
        body = _object(body)
        if _object(body.get("promptFeedback")).get("blockReason"):
            raise ProviderBlocked("the message was blocked")
        candidates = body.get("candidates")
        candidate = _object(candidates[0]) if isinstance(candidates, list) and candidates else {}
        if candidate.get("finishReason") in _REFUSALS:
            raise ProviderBlocked("the reply was blocked")
        parts = _object(candidate.get("content")).get("parts")

        words: list[str] = []
        calls: list[ToolCall] = []
        for part in map(_object, parts if isinstance(parts, list) else []):
            if part.get("thought"):
                continue
            if isinstance(part.get("text"), str):
                words.append(part["text"])
            call = _object(part.get("functionCall"))
            if isinstance(call.get("name"), str):
                # Unchecked: the action checker decides what may reach the phone.
                calls.append(ToolCall(call["name"], _object(call.get("args"))))

        text = "".join(words).strip()
        if not text and not calls:
            raise ProviderUnavailable("the answer was empty")
        return ProviderResult(text=text, tool_calls=calls, provider=self.name)


def _parts(message: ChatMessage) -> list[dict[str, Any]]:
    """The words of a message, and its photo as inline data (D-061)."""
    parts: list[dict[str, Any]] = [{"text": message.text}]
    if message.photo is not None:
        parts.append(
            {
                "inlineData": {
                    "mimeType": message.photo.mime_type,
                    "data": base64.b64encode(message.photo.data).decode("ascii"),
                }
            }
        )
    return parts


def _object(value: Any) -> dict[str, Any]:
    return value if isinstance(value, dict) else {}
