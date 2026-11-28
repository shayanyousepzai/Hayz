# 05 — Technical Architecture

**Status:** Approved 2026-11-28 · Validates D-009 to D-012

## 1. Picture
```
PHONE (Android app)                         LAPTOP (backend)                 INTERNET
┌───────────────────────────┐   request    ┌──────────────────────┐        ┌────────┐
│ Screens (Compose)         │─────────────▶│ Auth + rate limit    │        │        │
│ Offline command router    │              │ Request validation   │───────▶│ Gemini │
│ Tool checker + executor   │◀─────────────│ Provider manager     │◀───────│        │
│ Room database (your data) │ reply +      │ Tool-call validator  │        └────────┘
│ Keystore (device token)   │ proposed     │ SQLite (pairing,     │
└───────────────────────────┘ actions      │  usage counts)       │
                                           └──────────────────────┘
```
**Key idea:** the AI only *proposes*. The backend checks the proposal, the phone checks it again, you
confirm, and only the phone acts.

## 2. Technology check
| Choice | Verdict | Why / alternative |
|--------|---------|-------------------|
| Kotlin + Compose + Material 3 | Keep | Standard native Android. Builds are heavy on this laptop (R-01) |
| Python + FastAPI | Keep | Beginner-friendly, automatic test page at `/docs` |
| Backend at all | Keep | The only way to keep the API key out of the app |
| SQLite via `sqlite3` | Keep (D-032) | Tiny schema |
| Room on Android | Keep | Your data lives here (D-019) |
| Docker | Not used | Costs RAM and disk |
| Dependency injection framework | Not used at first | Fewer build steps and concepts |

## 3. Change to brief §4 (approved: D-019 and D-026)
| Responsibility | Brief | Now |
|----------------|-------|----------|
| Memory management | Backend | Phone |
| Conversation orchestration | Backend | Phone keeps history; backend trims and forwards context |
| Tool coordination | Backend | Backend validates; phone validates and executes |

Effect on backend-first (D-002): Block 1 gets smaller; memory is built with the app in Blocks 2–3.

## 4. Repository layout
```
PROJECTX/
  docs/  branding/  CLAUDE.md  .gitignore
  backend/
    app/
      main.py  config.py  errors.py
      api/        health.py  pairing.py  chat.py
      auth/       tokens.py  pairing.py
      limits/     rate_limit.py
      db/         database.py  schema.sql
      providers/  base.py  fake.py  gemini.py  provider_manager.py
      tools/      schemas.py  validator.py
      cli.py
    tests/  requirements.txt  .env.example  README.md
  android/        (created in task B1-T10)
```
`anthropic.py` and `ollama.py` are added only when those providers are built.

## 5. API (version `/v1`)
| Method and path | Auth | Purpose |
|-----------------|------|---------|
| `GET /v1/health` | None | `{"status":"ok"}` only |
| `POST /v1/pair` | One-time code | Returns the device token once |
| `POST /v1/chat` | Token | Messages in, reply and proposed actions out |
| `POST /v1/unpair` | Token | Revokes this token |

```json
// request
{ "messages": [{"role": "user", "text": "Remind me at 6 to call home"}],
  "client_time": "2026-11-28T17:00:00+05:30", "request_id": "uuid" }
// response
{ "reply": "Here's the reminder.",
  "actions": [{"id": "a1", "tool": "create_reminder",
               "args": {"text": "Call home", "at": "2026-11-28T18:00:00+05:30"}}],
  "provider": "gemini" }
// error
{ "error": {"code": "rate_limited", "message": "Too many requests", "retry_after": 30} }
```
Error codes: `invalid_request`, `unauthorized`, `rate_limited`, `provider_unavailable`,
`provider_quota`, `provider_blocked`, `internal`.

## 6. Limits (configurable defaults)
20 requests per minute and 200 per day per device · 4,000 characters per message · 20 messages and
12,000 characters of context · 64 KB request body · 3 actions per reply · 30 s provider timeout ·
1 retry · one active pairing code at a time, 5 attempts, valid 10 minutes.

## 7. Authentication (D-027)
1. On the laptop, `py -m app.cli pair` prints a one-time code.
2. The phone sends it to `/v1/pair`.
3. The backend returns a random 256-bit token and stores only its hash.
4. The phone encrypts the token with a key held in Android Keystore.
5. Every chat request carries it. Revoke from the laptop or the app.

## 8. Data
**Backend:** `devices(id, name, token_hash, created_at, revoked_at)`,
`pairing_codes(code_hash, expires_at, attempts, used_at)`, `usage(device_id, day, count)`.
No message text is stored or logged.

**Phone:** `conversation`, `message(role, text, local_only, created_at)`, `note`,
`reminder(text, due_at, status, exact)`, `memory(text, created_at, updated_at)`,
`action_log(tool, summary, status, created_at)`; settings in DataStore.

## 9. Connection
Development: `adb reverse tcp:8000 tcp:8000`, so the phone's `127.0.0.1:8000` reaches the laptop over
USB. The server listens on `127.0.0.1` only. It moves online before release (D-041); the host, HTTPS
setup and cost are still to be chosen (Q-05). The app keeps the server address in one setting.

## 10. Android structure
Text is UTF-8 end to end, and length limits count characters, not bytes. Screen text lives in string
resources so translations can be added, and layouts use start/end so right-to-left works (D-014).

One app module; screens → view models → repositories → Room, network, device tools. Offline router and
tool checker are plain Kotlin so they can be unit-tested without a phone. `minSdk 34`; target the
current stable API at setup time.

## 11. Testing
| Layer | Tool | Runs |
|-------|------|------|
| Backend | `pytest` with FastAPI test client and fake provider | Every task; no internet, no cost |
| Android logic | Unit tests | On the laptop |
| Android storage and UI | Instrumented tests | On your phone |
| Real Gemini | Small opt-in test | Only when asked; uses free quota |
