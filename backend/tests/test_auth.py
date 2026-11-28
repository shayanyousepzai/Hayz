from datetime import timedelta

import pytest

from app import cli
from app.auth.pairing import create_pairing_code, list_devices, utc_now
from app.auth.tokens import CODE_ALPHABET, format_code, hash_secret


def new_code(db, settings, **kw):
    code, _ = create_pairing_code(db, settings, **kw)
    return code


def pair(client, code, **extra):
    return client.post("/v1/pair", json={"code": code, **extra})


def auth(token):
    return {"Authorization": f"Bearer {token}"}


def assert_unauthorized(response):
    assert response.status_code == 401
    assert response.json()["error"]["code"] == "unauthorized"
    assert set(response.json()) == {"error"}


# --- valid pairing -------------------------------------------------------------

def test_valid_code_returns_token_that_opens_protected_routes(client, db, settings):
    response = pair(client, new_code(db, settings), device_name="Pixel")
    assert response.status_code == 200
    token = response.json()["token"]
    assert len(token) >= 43  # 256 bits in URL-safe base64
    assert client.get("/v1/test-protected", headers=auth(token)).status_code == 200
    assert [d.name for d in list_devices(db)] == ["Pixel"]


def test_code_is_accepted_in_lower_case_and_with_dash(client, db, settings):
    code = new_code(db, settings)
    assert pair(client, format_code(code).lower()).status_code == 200


def test_only_hashes_are_stored(client, db, settings):
    code = new_code(db, settings)
    token = pair(client, code).json()["token"]
    dump = "\n".join(db.iterdump())
    assert code not in dump
    assert token not in dump
    assert hash_secret(token) in dump


def test_codes_are_random_and_readable(db, settings):
    codes = {new_code(db, settings) for _ in range(50)}
    assert len(codes) == 50
    assert all(len(c) == 8 and set(c) <= set(CODE_ALPHABET) for c in codes)


# --- refused pairing ------------------------------------------------------------

def test_wrong_code_is_refused(client, db, settings):
    new_code(db, settings)
    assert_unauthorized(pair(client, "AAAA-AAAA"))


def test_no_code_made_is_refused(client):
    assert_unauthorized(pair(client, "AAAA-AAAA"))


def test_expired_code_is_refused(client, db, settings):
    code = new_code(db, settings, now=utc_now() - timedelta(minutes=settings.pairing_code_minutes + 1))
    assert_unauthorized(pair(client, code))


def test_used_code_cannot_be_reused(client, db, settings):
    code = new_code(db, settings)
    assert pair(client, code).status_code == 200
    assert_unauthorized(pair(client, code))


def test_right_code_fails_after_attempt_limit(client, db, settings):
    code = new_code(db, settings)
    for _ in range(settings.pairing_code_attempts):
        assert_unauthorized(pair(client, "AAAA-AAAA"))
    assert_unauthorized(pair(client, code))  # the 6th try, even with the right code


def test_right_code_works_on_last_allowed_attempt(client, db, settings):
    code = new_code(db, settings)
    for _ in range(settings.pairing_code_attempts - 1):
        assert_unauthorized(pair(client, "AAAA-AAAA"))
    assert pair(client, code).status_code == 200


def test_new_code_cancels_the_old_one(client, db, settings):
    old = new_code(db, settings)
    new = new_code(db, settings)
    assert_unauthorized(pair(client, old))
    assert pair(client, new).status_code == 200


def test_extra_fields_are_rejected(client, db, settings):
    response = pair(client, new_code(db, settings), is_admin=True)
    assert response.status_code == 400
    assert response.json() == {"error": {"code": "invalid_request", "message": "Unknown field: is_admin"}}


@pytest.mark.parametrize("hostile", ["' OR '1'='1", "x'); DROP TABLE devices;--", "😺" * 10])
def test_hostile_strings_do_nothing(client, db, settings, hostile):
    code = new_code(db, settings)
    assert pair(client, hostile).status_code in (400, 401)  # too long is 400, wrong is 401
    response = pair(client, code, device_name=hostile[:50])
    assert response.status_code == 200
    assert list_devices(db)[0].name == hostile[:50]


# --- token checks -----------------------------------------------------------------

@pytest.mark.parametrize(
    "headers",
    [{}, {"Authorization": "Bearer"}, {"Authorization": "Bearer not-a-real-token"}, {"Authorization": "Basic abc"}],
)
def test_protected_route_refuses_without_valid_token(client, headers):
    assert_unauthorized(client.get("/v1/test-protected", headers=headers))


def test_unpair_revokes_the_token(client, db, settings):
    token = pair(client, new_code(db, settings)).json()["token"]
    response = client.post("/v1/unpair", headers=auth(token))
    assert response.status_code == 200
    assert response.json() == {"status": "unpaired"}
    assert_unauthorized(client.get("/v1/test-protected", headers=auth(token)))
    assert_unauthorized(client.post("/v1/unpair", headers=auth(token)))


def test_unpair_needs_a_token(client):
    assert_unauthorized(client.post("/v1/unpair"))


def test_pairing_a_new_phone_signs_out_the_old_one(client, db, settings):
    first = pair(client, new_code(db, settings)).json()["token"]
    second = pair(client, new_code(db, settings)).json()["token"]
    assert_unauthorized(client.get("/v1/test-protected", headers=auth(first)))
    assert client.get("/v1/test-protected", headers=auth(second)).status_code == 200


# --- laptop commands ----------------------------------------------------------------

def test_cli_pair_prints_a_working_code(client, settings, capsys):
    assert cli.main(["pair"]) == 0
    out = capsys.readouterr().out
    code = out.split("Pairing code: ")[1].split()[0]
    assert pair(client, code).status_code == 200


def test_cli_revoke_signs_a_device_out(client, db, settings, capsys):
    token = pair(client, new_code(db, settings)).json()["token"]
    device_id = list_devices(db)[0].id
    assert cli.main(["revoke", str(device_id)]) == 0
    assert_unauthorized(client.get("/v1/test-protected", headers=auth(token)))
    assert cli.main(["revoke", str(device_id)]) == 1


def test_cli_devices_lists_without_secrets(client, db, settings, capsys):
    token = pair(client, new_code(db, settings), device_name="Pixel").json()["token"]
    assert cli.main(["devices"]) == 0
    out = capsys.readouterr().out
    assert "Pixel" in out and "active" in out
    assert token not in out and hash_secret(token) not in out
