"""Refuse request bodies larger than PA_MAX_BODY_BYTES (64 KB).

POST /v1/chat may carry one photo (D-061), so it alone is allowed PA_MAX_CHAT_BODY_BYTES (1.5 MB).
"""

import json

from starlette.types import ASGIApp, Message, Receive, Scope, Send

from app import config
from app.errors import error_body


class BodySizeLimitMiddleware:
    def __init__(self, app: ASGIApp):
        self.app = app

    async def __call__(self, scope: Scope, receive: Receive, send: Send) -> None:
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return
        settings = config.get_settings()
        limit = settings.max_chat_body_bytes if scope.get("path") == "/v1/chat" else settings.max_body_bytes

        declared = dict(scope.get("headers") or []).get(b"content-length")
        if declared is not None:
            try:
                too_big = int(declared) > limit
            except ValueError:
                too_big = True
            if too_big:
                await _refuse(send)
                return

        # Read the body here, stopping as soon as it passes the limit, so a missing or
        # wrong length header cannot sneak a large body through. Then hand it on.
        chunks: list[bytes] = []
        size = 0
        while True:
            message = await receive()
            if message["type"] != "http.request":
                break  # client went away
            chunk = message.get("body", b"")
            size += len(chunk)
            if size > limit:
                await _refuse(send)
                return
            chunks.append(chunk)
            if not message.get("more_body", False):
                break

        body = b"".join(chunks)
        sent = False

        async def replay() -> Message:
            nonlocal sent
            if not sent:
                sent = True
                return {"type": "http.request", "body": body, "more_body": False}
            return await receive()

        await self.app(scope, replay, send)


async def _refuse(send: Send) -> None:
    body = json.dumps(error_body("invalid_request", "Request body is too large"), separators=(",", ":")).encode()
    await send(
        {
            "type": "http.response.start",
            "status": 413,
            "headers": [(b"content-type", b"application/json"), (b"content-length", str(len(body)).encode())],
        }
    )
    await send({"type": "http.response.body", "body": body})
