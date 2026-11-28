"""Every failure the API returns uses one format (architecture §5):

    {"error": {"code": "rate_limited", "message": "Too many requests", "retry_after": 30}}

`retry_after` appears only on `rate_limited`. Replies never contain stack traces, internal
details or anything the user sent. Logs record only the error type and the path.
"""

import json
import logging

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from starlette.exceptions import HTTPException as StarletteHTTPException
from starlette.types import ASGIApp, Receive, Scope, Send

log = logging.getLogger("projectx")

ERROR_CODES = {
    "invalid_request",
    "unauthorized",
    "rate_limited",
    "provider_unavailable",
    "provider_quota",
    "provider_blocked",
    "internal",
}


class ApiError(Exception):
    def __init__(
        self,
        status: int,
        code: str,
        message: str,
        *,
        retry_after: int | None = None,
        headers: dict[str, str] | None = None,
    ):
        assert code in ERROR_CODES, code
        self.status = status
        self.code = code
        self.message = message
        self.retry_after = retry_after
        self.headers = dict(headers or {})
        if retry_after is not None:
            self.headers["Retry-After"] = str(retry_after)


def unauthorized(message: str = "Missing or invalid device token") -> ApiError:
    return ApiError(401, "unauthorized", message, headers={"WWW-Authenticate": "Bearer"})


def rate_limited(retry_after: int) -> ApiError:
    return ApiError(429, "rate_limited", "Too many requests", retry_after=retry_after)


def error_body(code: str, message: str, retry_after: int | None = None) -> dict:
    error: dict = {"code": code, "message": message}
    if retry_after is not None:
        error["retry_after"] = retry_after
    return {"error": error}


def error_response(exc: ApiError) -> JSONResponse:
    return JSONResponse(
        status_code=exc.status,
        content=error_body(exc.code, exc.message, exc.retry_after),
        headers=exc.headers or None,
    )


def _describe_validation(exc: RequestValidationError) -> str:
    """Name the first bad field and the rule it broke, without repeating the value."""
    first = exc.errors()[0]
    if first.get("type") == "json_invalid":
        return "Request body is not valid JSON"
    where = ".".join(str(p) for p in first.get("loc", ()) if p != "body") or "body"
    if first.get("type") == "extra_forbidden":
        return f"Unknown field: {where}"
    if first.get("type") == "missing":
        return f"Missing field: {where}"
    return f"Invalid field: {where} ({first.get('msg', 'invalid value')})"


async def _on_api_error(_: Request, exc: ApiError) -> JSONResponse:
    return error_response(exc)


async def _on_validation_error(_: Request, exc: RequestValidationError) -> JSONResponse:
    return error_response(ApiError(400, "invalid_request", _describe_validation(exc)))


async def _on_http_error(_: Request, exc: StarletteHTTPException) -> JSONResponse:
    messages = {404: "Not found", 405: "Method not allowed"}
    return error_response(
        ApiError(exc.status_code, "invalid_request", messages.get(exc.status_code, "Request refused"))
        if exc.status_code < 500
        else ApiError(500, "internal", "Something went wrong")
    )


class CatchAllMiddleware:
    """Turns any unexpected crash into a plain 500 reply.

    Starlette's own handler would also print the full traceback, which can contain
    request data, so the crash is caught here and only its type is logged.
    """

    def __init__(self, app: ASGIApp):
        self.app = app

    async def __call__(self, scope: Scope, receive: Receive, send: Send) -> None:
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return
        started = False

        async def send_wrapper(message):
            nonlocal started
            if message["type"] == "http.response.start":
                started = True
            await send(message)

        try:
            await self.app(scope, receive, send_wrapper)
        except Exception as exc:  # noqa: BLE001 - this is the last line of defence
            log.error("internal error %s on %s %s", type(exc).__name__, scope.get("method"), scope.get("path"))
            if started:
                return
            body = json.dumps(error_body("internal", "Something went wrong"), separators=(",", ":")).encode()
            await send(
                {
                    "type": "http.response.start",
                    "status": 500,
                    "headers": [(b"content-type", b"application/json"), (b"content-length", str(len(body)).encode())],
                }
            )
            await send({"type": "http.response.body", "body": body})


def install_error_handlers(app: FastAPI) -> None:
    app.add_exception_handler(ApiError, _on_api_error)
    app.add_exception_handler(RequestValidationError, _on_validation_error)
    app.add_exception_handler(StarletteHTTPException, _on_http_error)
