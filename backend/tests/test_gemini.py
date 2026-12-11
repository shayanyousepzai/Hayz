"""The Gemini provider, tested against a pretend Google: no internet and no real key."""

import asyncio
import json
import logging

import httpx
import pytest
from pydantic import SecretStr

from app.providers.base import (
    ChatContext,
    ChatMessage,
    Photo,
    ProviderBlocked,
    ProviderMisconfigured,
    ProviderQuota,
    ProviderUnavailable,
    ToolCall,
)
from app.providers.gemini import GeminiProvider
from app.providers.provider_manager import ProviderManager
from app.tools.schemas import tool_definitions

KEY = "pretend-key-never-real-123456"
CONTEXT = ChatContext(client_time="2026-11-29T10:00:00+05:30", instructions="Be brief. It is 10:00.")
MESSAGES = [ChatMessage("user", "hello"), ChatMessage("assistant", "hi"), ChatMessage("user", "secret dentist at 6")]


def answer(*parts, finish="STOP"):
    return {"candidates": [{"content": {"role": "model", "parts": list(parts)}, "finishReason": finish}]}


class PretendGoogle:
    def __init__(self, body=None, status=200, raw=None, fail=None):
        self.body = answer({"text": "Hello there."}) if body is None else body
        self.status, self.raw, self.fail = status, raw, fail
        self.requests: list[httpx.Request] = []

    def __call__(self, request: httpx.Request) -> httpx.Response:
        self.requests.append(request)
        if self.fail:
            raise self.fail
        if self.raw is not None:
            return httpx.Response(self.status, content=self.raw)
        return httpx.Response(self.status, json=self.body)


def ask(google, messages=MESSAGES, tools=None, model="gemini-3.8-flash"):
    provider = GeminiProvider(SecretStr(KEY), model, timeout_seconds=5, transport=httpx.MockTransport(google))
    return asyncio.run(provider.generate(messages, tool_definitions() if tools is None else tools, CONTEXT))


def test_the_request_goes_to_google_with_the_key_in_a_header_only():
    google = PretendGoogle()
    ask(google)
    [request] = google.requests
    assert request.method == "POST"
    assert str(request.url) == (
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent"
    )
    assert request.headers["x-goog-api-key"] == KEY
    assert KEY not in str(request.url) and KEY not in request.content.decode()


def test_the_conversation_instructions_and_actions_are_sent():
    google = PretendGoogle()
    ask(google)
    sent = json.loads(google.requests[0].content)
    assert sent["systemInstruction"] == {"parts": [{"text": "Be brief. It is 10:00."}]}
    assert sent["contents"] == [
        {"role": "user", "parts": [{"text": "hello"}]},
        {"role": "model", "parts": [{"text": "hi"}]},
        {"role": "user", "parts": [{"text": "secret dentist at 6"}]},
    ]
    declarations = sent["tools"][0]["functionDeclarations"]
    assert [d["name"] for d in declarations] == [t["name"] for t in tool_definitions()]
    timer = next(d for d in declarations if d["name"] == "set_timer")
    assert timer["parametersJsonSchema"]["required"] == ["seconds"]
    assert timer["description"]
    assert sent["generationConfig"] == {"maxOutputTokens": 4096, "thinkingConfig": {"thinkingLevel": "low"}}


def test_a_photo_is_sent_inline_with_its_message():
    google = PretendGoogle()
    photo = Photo("image/jpeg", b"\xff\xd8\xffphoto")
    ask(google, messages=[ChatMessage("user", "Photo: what is this?", photo)])
    [content] = json.loads(google.requests[0].content)["contents"]
    assert content["parts"] == [
        {"text": "Photo: what is this?"},
        {"inlineData": {"mimeType": "image/jpeg", "data": "/9j/cGhvdG8="}},
    ]


def test_without_actions_no_tools_are_sent():
    google = PretendGoogle()
    ask(google, tools=[])
    assert "tools" not in json.loads(google.requests[0].content)


def test_older_models_are_not_given_the_thinking_setting():
    google = PretendGoogle()
    ask(google, model="gemini-2.5-flash-lite")
    assert json.loads(google.requests[0].content)["generationConfig"] == {"maxOutputTokens": 4096}


def test_a_conversation_never_starts_with_the_assistant():
    google = PretendGoogle()
    ask(google, messages=[ChatMessage("assistant", "left over"), ChatMessage("user", "now")])
    assert [c["role"] for c in json.loads(google.requests[0].content)["contents"]] == ["user"]


def test_a_reply_joins_the_text_and_leaves_out_thinking():
    google = PretendGoogle(answer({"text": "hmm", "thought": True}, {"text": "نمستے "}, {"text": "there"}))
    result = ask(google)
    assert (result.text, result.tool_calls, result.provider) == ("نمستے there", [], "gemini")


def test_a_proposed_action_comes_back_unchecked_for_the_validator():
    call = {"functionCall": {"name": "set_timer", "args": {"seconds": 300}}, "thoughtSignature": "abc"}
    result = ask(PretendGoogle(answer(call)))
    assert result.text == ""
    assert result.tool_calls == [ToolCall("set_timer", {"seconds": 300})]


def test_an_action_without_arguments_is_still_passed_on():
    result = ask(PretendGoogle(answer({"text": "ok"}, {"functionCall": {"name": "open_app"}})))
    assert result.tool_calls == [ToolCall("open_app", {})]


def test_a_reply_cut_short_by_length_keeps_what_arrived():
    assert ask(PretendGoogle(answer({"text": "half a"}, finish="MAX_TOKENS"))).text == "half a"


def test_the_free_limit_is_reported_as_quota():
    with pytest.raises(ProviderQuota):
        ask(PretendGoogle({"error": {"status": "RESOURCE_EXHAUSTED"}}, status=429))


@pytest.mark.parametrize("body", [
    {"promptFeedback": {"blockReason": "SAFETY"}},
    answer(finish="SAFETY"),
    answer(finish="PROHIBITED_CONTENT"),
    answer(finish="BLOCKLIST"),
    answer(finish="SPII"),
    answer(finish="RECITATION"),
    {"candidates": [{"finishReason": "SAFETY"}]},
])
def test_a_refusal_by_the_safety_filter_is_reported_as_blocked(body):
    with pytest.raises(ProviderBlocked):
        ask(PretendGoogle(body))


@pytest.mark.parametrize("status", [400, 401, 403, 404])
def test_a_bad_key_model_or_request_is_a_setup_problem(status):
    with pytest.raises(ProviderMisconfigured):
        ask(PretendGoogle({"error": {"message": "API key not valid"}}, status=status))


@pytest.mark.parametrize("status", [500, 502, 503, 504, 418])
def test_trouble_at_google_is_unavailable(status):
    with pytest.raises(ProviderUnavailable):
        ask(PretendGoogle({"error": {}}, status=status))


@pytest.mark.parametrize("failure", [httpx.ConnectError("no network"), httpx.ReadTimeout("slow")])
def test_no_connection_or_no_answer_is_unavailable(failure):
    with pytest.raises(ProviderUnavailable):
        ask(PretendGoogle(fail=failure))


@pytest.mark.parametrize("google", [
    PretendGoogle(raw=b"<html>"),
    PretendGoogle(raw=b"[]"),
    PretendGoogle({}),
    PretendGoogle({"candidates": []}),
    PretendGoogle({"candidates": [{}]}),
    PretendGoogle({"candidates": "odd"}),
    PretendGoogle(answer()),
    PretendGoogle(answer({"text": "only thinking", "thought": True})),
    PretendGoogle(answer({"functionCall": {"args": {}}})),
    PretendGoogle(answer(finish="MALFORMED_FUNCTION_CALL")),
])
def test_an_answer_with_nothing_usable_is_unavailable_not_a_crash(google):
    with pytest.raises(ProviderUnavailable):
        ask(google)


@pytest.mark.parametrize("google", [PretendGoogle(), PretendGoogle({"error": {"message": "secret dentist"}}, status=400)])
def test_the_key_and_the_messages_never_reach_logs_or_errors(google, caplog):
    with caplog.at_level(logging.DEBUG):
        try:
            ask(google)
        except ProviderMisconfigured as exc:
            assert KEY not in str(exc) and "dentist" not in str(exc)
    assert KEY not in caplog.text
    assert "dentist" not in caplog.text


def test_the_server_log_says_why_without_repeating_google(caplog):
    google = PretendGoogle({"error": {"message": "secret dentist"}}, status=403)
    provider = GeminiProvider(SecretStr(KEY), "gemini-3.8-flash", 5, transport=httpx.MockTransport(google))
    with pytest.raises(ProviderMisconfigured):
        asyncio.run(ProviderManager(provider, timeout_seconds=5, retries=0).generate(MESSAGES, [], CONTEXT))
    assert "HTTP 403" in caplog.text
    assert "dentist" not in caplog.text and KEY not in caplog.text


def test_the_key_is_hidden_when_the_provider_is_printed():
    provider = GeminiProvider(SecretStr(KEY), "gemini-3.8-flash", timeout_seconds=5)
    assert KEY not in repr(provider) + str(vars(provider))
