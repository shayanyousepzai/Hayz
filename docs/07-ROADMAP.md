# 07 — Five-Block Development Roadmap

**Status:** Approved 2026-11-28 · Block 1 is detailed; Blocks 2–5 are outlined and detailed
before each starts (D-037).

**Loop for every task:** plan → implement → explain → test → you verify → you approve.
Commits happen when you ask for them.

## Block 1 — Foundation (backend first)

### B1-T01 Python project setup
- **Objective / why:** an isolated, repeatable environment. · **Depends on:** approved documents.
- **Files:** `backend/requirements.txt`, `backend/README.md`.
- **Do:** create `.venv`; add FastAPI, Uvicorn, Pydantic settings, pytest, httpx; pin installed versions; confirm Python 3.14 support.
- **Security:** official package names only; `.venv` ignored.
- **Auto test:** `pytest` runs. **Manual:** activate, list packages.
- **Accept:** clean install from `requirements.txt`. **Output:** working environment.

### B1-T02 Health endpoint
- **Objective / why:** first running server. · **Depends on:** T01.
- **Files:** `app/main.py`, `app/api/health.py`, `tests/test_health.py`.
- **Do:** `GET /v1/health`; run on `127.0.0.1`.
- **Security:** no version or system details returned.
- **Auto test:** 200 and exact body. **Manual:** open `/docs`, call it.
- **Accept:** test passes and you see the reply. **Output:** running API.

### B1-T03 Configuration and secrets
- **Objective / why:** settings outside code. · **Depends on:** T02.
- **Files:** `app/config.py`, `.env.example`, `tests/test_config.py`.
- **Do:** typed settings, limits from architecture §6, clear startup errors.
- **Security:** `.env` never tracked; secrets masked in logs.
- **Auto test:** defaults, bad values, masking. **Manual:** `git status` hides `.env`.
- **Accept:** no secret in tracked files. **Output:** configuration.

### B1-T04 Database and pairing
- **Objective / why:** only your phone may use the backend. · **Depends on:** T03.
- **Files:** `app/db/*`, `app/auth/*`, `app/api/pairing.py`, `app/cli.py`, `tests/test_auth.py`.
- **Do:** schema, pair command, `/v1/pair`, `/v1/unpair`, token check.
- **Security:** hashed codes and tokens; secure random; parameterised SQL.
- **Auto test:** valid, wrong, expired, reused, attempt limit, revoked. **Manual:** pair from `/docs`.
- **Accept:** protected test route gives 401 without a valid token. **Output:** authentication.

### B1-T05 Validation, errors, rate limits
- **Objective / why:** stop bad or excessive requests. · **Depends on:** T04.
- **Files:** `app/errors.py`, `app/limits/rate_limit.py`, tests.
- **Do:** error format, size limits, per-minute and per-day counts.
- **Security:** no stack traces or message text in responses or logs.
- **Auto test:** over limit → 429; oversize and extra fields rejected. **Manual:** trigger each.
- **Accept:** limits match §6. **Output:** hardened base.

### B1-T06 Provider layer with fake provider
- **Objective / why:** swap AI services; free tests. · **Depends on:** T03.
- **Files:** `app/providers/base.py`, `fake.py`, `provider_manager.py`, tests.
- **Do:** interface, result and error types, selection, timeout, one retry.
- **Security:** no automatic paid fallback.
- **Auto test:** success, timeout, quota, unknown provider. **Manual:** switch fake behaviour in config.
- **Accept:** chat code never names a specific provider. **Output:** abstraction.

### B1-T07 Tool schemas and validator
- **Objective / why:** AI proposals are untrusted. · **Depends on:** T06.
- **Files:** `app/tools/*`, tests.
- **Do:** tools in AI spec §3; reject unknown or invalid; cap at 3.
- **Security:** fail closed.
- **Auto test:** every boundary value, past times, extra fields. **Manual:** read rejected examples.
- **Accept:** only valid actions pass. **Output:** validator.

### B1-T08 Chat endpoint
- **Objective / why:** the whole path, without real AI. · **Depends on:** T05–T07.
- **Files:** `app/api/chat.py`, `tests/test_chat.py`.
- **Do:** request → fake provider → validated response.
- **Security:** auth and limits applied; nothing stored.
- **Auto test:** reply, action, each error code, logs free of text. **Manual:** pair and chat in `/docs`.
- **Accept:** contract matches architecture §5. **Output:** working backend.

### B1-T09 Documentation and GitHub
- **Objective / why:** you can restart it alone; backup. · **Depends on:** T08.
- **Files:** `backend/README.md`, `docs/README.md`.
- **Do:** run guide; with your approval, a **private** repository under your GitHub account.
- **Security:** secret scan before the first push.
- **Auto test:** full suite. **Manual:** follow the guide in a new terminal.
- **Accept:** you start and test it unaided. **Output:** documented backend.

### B1-T10 Android setup and first connection
- **Objective / why:** prove the phone can reach the backend. · **Depends on:** T08, setup checklist, free disk.
- **Files:** `android/` project with one screen and the existing launcher icon resources.
- **Do:** install Studio; `minSdk 34`; button calls `/v1/health` through `adb reverse`.
- **Security:** `http` allowed to `127.0.0.1` in debug only; no keys in the app.
- **Auto test:** one unit test. **Manual:** button shows "ok" on your phone; unplug shows offline.
- **Accept:** runs on your phone. **Output:** first APK. If Studio is unusably slow, stop and decide.

**Block 1 accepted when:** all backend tests pass, you can pair and chat with the fake provider, and the
phone shows the health result.

## Block 2 — Mobile experience
Depends on Block 1 and brand decisions (Q-07).
Tasks: B2-T01 theme · T02 navigation and screens · T03 mascot states · T04 Room database · T05 chat
screen with backend · T06 pairing screen and token storage · T07 history · T08 voice buttons (no speech
yet) · T09 settings and privacy controls · T10 right-to-left, Devanagari and fonts (NFR-09).
**Build order and screen details:** [09-SCREEN-PLAN.md](09-SCREEN-PLAN.md) replaces the order above
(D-039). **After the screens:** T11 throwaway wake phrase test on the phone; the owner decides
whether hands-free goes ahead (D-040).
**Accepted when:** you chat with the fake provider on the phone, data survives restart, delete works,
and offline state shows.

## Block 3 — AI intelligence and voice
Depends on Block 2; re-check Gemini terms, region, model and limits; get an API key.
Tasks: T01 offline command router and `local only` marking · T02 memory screen and commands ·
T03 privacy notice · T04 Gemini adapter · T05 context trimming · T06 behaviour instructions ·
T07 errors and retry · T08 provider switching tests (fake and Gemini) · T09 speech to text ·
T10 text to speech · T11 AI test set · T12 language choice and per-language voice checks · T13 wake
phrase and assistant choice, only if the phone test passed (D-040).
**Order rule:** T01–T03 finish before real Gemini is switched on, so "remember …" is never sent to it.
**Changed by D-046:** Gemini is switched on first. T03 (privacy notice), T04 (Gemini connection) and
the part of T01 that keeps "remember …" on the phone are done. The rest of T01 (offline command router
and `local only` marking) and T02 (Memory screen and commands) were built on 2026-12-04; they still need
the Android build on the owner's PC and the phone test (D-045).
Proposed AI actions are not executed until Block 4.
**Accepted when:** FR-01 to FR-04, FR-10, FR-19, FR-21 and NFR-06 pass and the AI test set passes.

## Block 4 — Device actions
Depends on Block 3.
Tasks: T01 tool checker and confirmation cards · T02 open apps · T03 alarms and timers · T04 notes ·
T05 reminders and restart handling · T06 remaining offline commands · T07 permission flows ·
T08 calendar and navigation (Should) · T09 up to 3 actions (Should) · T10 contact lookup ·
T11 spoken confirmation · T12 calls and SMS · T13 WhatsApp messages.
**Order rule:** T10 and T11 finish and pass their tests before T12 can place a real call or SMS.
**Progress (2026-12-04):** T05 (reminders and restart handling) and T06 (remaining offline commands)
were built; they still need the Android build on the owner's PC and the phone test (D-045).
**Accepted when:** FR-05 to FR-09, FR-12, FR-17 and FR-20 pass on your phone, including every refusal
case.

## Extra features (2026-12-11, D-060 to D-062)
Picked by the owner from a list of ideas: phone and music controls, repeating reminders, lists, the
morning brief with weather, asking about a photo, and reading messages aloud (phone only). Built on
the `more-features` branch with tests; the phone test follows D-058.

## Block 5 — Testing and release
Tasks: T01 security review against 06 · T02 secret and dependency scans · T03 API and auth tests ·
T04 accessibility, performance, battery, crashes · T05 signed release build and checksum · T06 privacy
notes · T07 seven days of your own use · T08 release candidate and known-risk report.
**Release network rule:** a release build allows HTTPS only, so using AI on it needs a hosting or local
HTTPS decision (Q-05). Until then, daily use is the debug build over USB or offline features. The
backend moves online before release (D-041), with a security review of the hosted setup.
**Accepted when:** all Must requirements pass, no known high-severity issue is open, and you approve.
