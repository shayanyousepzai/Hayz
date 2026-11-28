# PROJECTX backend

The Python program that sits between the phone app and the AI provider. See
[`docs/05-ARCHITECTURE.md`](../docs/05-ARCHITECTURE.md) for how it fits in.

Needs **Python 3.14** (tested with 3.14.6). Commands below are for Windows PowerShell, run from this
`backend` folder.

## First-time setup

```powershell
py -3.14 -m venv .venv
```

```powershell
.\.venv\Scripts\Activate.ps1
```

```powershell
py -m pip install -r requirements.txt
```

If PowerShell refuses to run `Activate.ps1`, run this once, then activate again:

```powershell
Set-ExecutionPolicy -Scope CurrentUser RemoteSigned
```

Check what is installed:

```powershell
py -m pip list
```

## Settings

The backend works with no settings file: the defaults are in `app/config.py` and match the limits in
the architecture doc. To change something, copy the example and edit the copy:

```powershell
Copy-Item .env.example .env
```

`.env` is ignored by Git, so it is the only place your Gemini key should ever go (Block 3). If a
setting is wrong or misspelt, the server refuses to start and tells you which one. Check that Git
cannot see `.env`:

```powershell
git status
```

## The pretend AI

Until the real AI is connected (Part 3), the backend uses a pretend one that costs nothing and needs no
internet. Change how it behaves with `PA_FAKE_BEHAVIOUR` in `.env`:

| Value | What happens |
|-------|--------------|
| `reply` | Answers "Fake reply: ..." (default) |
| `action` | Also suggests a 5-minute timer |
| `timeout` | Never answers, so the 30-second limit kicks in |
| `down` | Acts as if the AI service is unreachable |
| `quota` | Acts as if the free limit is used up |
| `blocked` | Acts as if a safety filter refused the message |
| `flaky` | Fails once, then works on the automatic retry |

If the AI fails, the backend tries once more for timeouts and outages, then gives up. It never
switches to another AI service by itself.

## What the AI may suggest

The AI can only *suggest* actions. `app/tools/` lists the ten allowed ones (open an app, alarm,
timer, reminder, note, directions, calendar event, call, SMS, WhatsApp) with strict rules for each
value. Before anything reaches the phone, the checker drops a suggestion that:

- is not on the list (for example "delete notes" or "make a payment"),
- has a missing, extra or wrong-type value, or text that is too long,
- has a reminder or event time that is already past (judged by the phone's clock),
- is beyond the third one in a reply.

The phone checks again and asks you before acting.

## Run the tests

```powershell
py -m pytest
```

## Start the server

```powershell
py -m uvicorn app.main:app --host 127.0.0.1 --port 8000 --no-server-header
```

Then open <http://127.0.0.1:8000/docs> and try `GET /v1/health`. It should reply `{"status":"ok"}`.
The server listens on `127.0.0.1` only, so nothing else on your network can reach it.

## Pair your phone

Only a paired device can use the backend. Make a one-time code on the laptop:

```powershell
py -m app.cli pair
```

It prints a code like `ABCD-EFGH` that works once, for 10 minutes, with 5 tries. Until the phone app
exists, you can try it in <http://127.0.0.1:8000/docs>: open `POST /v1/pair`, send the code, and you
get a token back once. Click **Authorize**, paste the token, and `POST /v1/unpair` signs it out again.

Pairing a new phone signs out the one paired before (one device, D-027). Other commands:

```powershell
py -m app.cli devices
```

```powershell
py -m app.cli revoke 1
```

Use `revoke` with the number from `devices` if the phone is lost. The database file
`projectx.db` lives in this folder, holds only hashes, and is ignored by Git.

## Chat

`POST /v1/chat` is the main route. The phone sends the conversation and its local time:

```json
{"messages": [{"role": "user", "text": "Remind me at 6 to call home"}],
 "client_time": "2026-11-28T17:00:00+05:30", "request_id": "6f1c2b0e-8a4e-4d0b-9a63-2a7f8c2d1e55"}
```

and gets back a reply plus checked suggestions:

```json
{"reply": "Here's the reminder.",
 "actions": [{"id": "a1", "tool": "create_reminder", "args": {"text": "Call home", "at": "2026-11-28T18:00:00+05:30"}}],
 "provider": "fake"}
```

Only the newest 20 messages, up to 12,000 characters, go to the AI. One message can be up to 4,000
characters. Nothing is saved, and the log shows only the request id, counts and the outcome.

Try it in `/docs`: pair, click **Authorize**, then send the example above to `POST /v1/chat`. Set
`PA_FAKE_BEHAVIOUR=action` in `.env` to see a suggestion come back.

## Errors and limits

Every refusal looks the same, so the phone app can handle it in one place:

```json
{"error": {"code": "rate_limited", "message": "Too many requests", "retry_after": 30}}
```

| What | Reply |
|------|-------|
| Bad JSON, missing or unknown field, value too long | 400 `invalid_request` (names the field, never repeats what you sent) |
| Body over 64 KB | 413 `invalid_request` |
| Missing, wrong or revoked token | 401 `unauthorized` |
| More than 20 requests a minute or 200 a day | 429 `rate_limited` with `retry_after` seconds |
| Unknown route | 404 `invalid_request` |
| Anything unexpected | 500 `internal` (the log records only the error type and path) |

The day resets at midnight UTC (5:30 AM in India). Limits can be changed in `.env`.

## Layout

```
backend/
  app/
    main.py         checks settings, creates the app, mounts routes under /v1
    config.py       typed settings from .env (all names start with PA_)
    errors.py       the {"error": {...}} reply format and crash guard
    cli.py          laptop commands: pair, devices, revoke
    api/health.py   GET /v1/health
    api/pairing.py  POST /v1/pair and /v1/unpair
    api/chat.py     POST /v1/chat (and instructions.py, the AI's behaviour rules)
    auth/           pairing codes, tokens, the token check
    db/             SQLite connection and schema.sql
    limits/         body size limit and per-device rate limits
    providers/      the AI connector: base.py (shape), fake.py, provider_manager.py
    tools/          the allowed actions (schemas.py) and their checker (validator.py)
  tests/            pytest tests (no internet needed)
  requirements.txt  exact package versions
```
