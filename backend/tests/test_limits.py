import logging
from datetime import UTC, datetime, timedelta

import pytest

from app.auth.pairing import create_pairing_code
from app.errors import ERROR_CODES
from app.limits import rate_limit
from app.limits.rate_limit import MinuteWindow


@pytest.fixture
def token(client, db, settings):
    code, _ = create_pairing_code(db, settings)
    return client.post("/v1/pair", json={"code": code}).json()["token"]


def auth(token):
    return {"Authorization": f"Bearer {token}"}


def assert_error(response, status, code):
    assert response.status_code == status
    body = response.json()
    assert set(body) == {"error"}
    assert body["error"]["code"] == code
    assert body["error"]["code"] in ERROR_CODES
    return body["error"]


# --- error format ----------------------------------------------------------------

def test_unknown_route_uses_error_format(client):
    assert assert_error(client.get("/v1/nope"), 404, "invalid_request")["message"] == "Not found"


def test_wrong_method_uses_error_format(client):
    assert_error(client.delete("/v1/health"), 405, "invalid_request")


def test_broken_json_is_invalid_request(client):
    response = client.post("/v1/pair", content=b"{not json", headers={"content-type": "application/json"})
    assert assert_error(response, 400, "invalid_request")["message"] == "Request body is not valid JSON"


def test_missing_field_is_named(client):
    assert assert_error(client.post("/v1/pair", json={}), 400, "invalid_request")["message"] == "Missing field: code"


def test_validation_error_never_echoes_the_value(client):
    secret = "my-private-note-" + "x" * 40
    response = client.post("/v1/pair", json={"code": secret})
    assert_error(response, 400, "invalid_request")
    assert secret not in response.text


def test_crash_gives_plain_500_without_details(client, caplog):
    with caplog.at_level(logging.DEBUG):
        response = client.get("/v1/test-crash")
    error = assert_error(response, 500, "internal")
    assert error["message"] == "Something went wrong"
    assert "secret user text" not in response.text
    assert "Traceback" not in response.text
    assert "RuntimeError" in caplog.text  # the type is logged
    assert "secret user text" not in caplog.text  # the content is not
    assert "Traceback" not in caplog.text


# --- body size ---------------------------------------------------------------------

def test_body_at_limit_is_accepted(client, settings):
    filler = "x" * (settings.max_body_bytes - len('{"a":""}'))
    response = client.post("/v1/test-echo", content=f'{{"a":"{filler}"}}', headers={"content-type": "application/json"})
    assert response.status_code == 200


def test_body_over_limit_is_refused(client, settings):
    filler = "x" * settings.max_body_bytes
    response = client.post("/v1/test-echo", json={"a": filler})
    assert assert_error(response, 413, "invalid_request")["message"] == "Request body is too large"


def test_body_without_length_header_is_still_counted(client, settings):
    def chunks():
        for _ in range(settings.max_body_bytes // 1000 + 2):
            yield b"x" * 1000

    response = client.post("/v1/test-echo", content=chunks(), headers={"content-type": "application/json"})
    assert_error(response, 413, "invalid_request")


def test_lying_length_header_is_refused(client):
    response = client.post("/v1/test-echo", content=b"{}", headers={"content-length": "abc"})
    assert response.status_code in (400, 413)


# --- rate limits ---------------------------------------------------------------------

def test_requests_under_minute_limit_pass(client, token, settings):
    for _ in range(settings.requests_per_minute):
        assert client.get("/v1/test-limited", headers=auth(token)).status_code == 200


def test_over_minute_limit_gives_429_with_retry_after(client, token, settings):
    for _ in range(settings.requests_per_minute):
        client.get("/v1/test-limited", headers=auth(token))
    response = client.get("/v1/test-limited", headers=auth(token))
    error = assert_error(response, 429, "rate_limited")
    assert 1 <= error["retry_after"] <= 60
    assert response.headers["Retry-After"] == str(error["retry_after"])


def test_minute_window_slides():
    now = [1000.0]
    window = MinuteWindow(clock=lambda: now[0])
    assert window.check_and_add(1, 2) is None
    now[0] += 30
    assert window.check_and_add(1, 2) is None
    assert window.check_and_add(1, 2) == 30  # oldest frees up in 30 s
    now[0] += 30
    assert window.check_and_add(1, 2) is None
    assert window.check_and_add(2, 2) is None  # other devices are separate


def test_over_day_limit_gives_429_until_midnight_utc(client, token, settings, monkeypatch):
    monkeypatch.setattr(rate_limit, "utc_now", lambda: datetime(2026, 11, 28, 23, 0, tzinfo=UTC))
    for _ in range(settings.requests_per_day):
        rate_limit.minute_window.reset()
        assert client.get("/v1/test-limited", headers=auth(token)).status_code == 200
    rate_limit.minute_window.reset()
    error = assert_error(client.get("/v1/test-limited", headers=auth(token)), 429, "rate_limited")
    assert error["retry_after"] == 3600


def test_day_limit_resets_next_day(client, token, settings, monkeypatch, db):
    day = [datetime(2026, 11, 28, 12, 0, tzinfo=UTC)]
    monkeypatch.setattr(rate_limit, "utc_now", lambda: day[0])
    db.execute("INSERT INTO usage (device_id, day, count) VALUES (1, '2026-11-28', ?)", (settings.requests_per_day,))
    db.commit()
    assert_error(client.get("/v1/test-limited", headers=auth(token)), 429, "rate_limited")
    day[0] += timedelta(days=1)
    assert client.get("/v1/test-limited", headers=auth(token)).status_code == 200


def test_day_refusal_does_not_use_up_minute_slots(client, token, settings, monkeypatch, db):
    db.execute(
        "INSERT INTO usage (device_id, day, count) VALUES (1, ?, ?)",
        (rate_limit.utc_now().date().isoformat(), settings.requests_per_day),
    )
    db.commit()
    for _ in range(settings.requests_per_minute + 3):
        client.get("/v1/test-limited", headers=auth(token))
    assert len(rate_limit.minute_window._hits[1]) == 0


def test_strangers_are_refused_before_counting(client):
    response = client.get("/v1/test-limited", headers=auth("not-a-token"))
    assert_error(response, 401, "unauthorized")
    assert not rate_limit.minute_window._hits
