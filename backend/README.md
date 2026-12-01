# Hayz backend

The program on your laptop that the phone app talks to. It checks that the request really comes
from your phone, passes your message to the AI, checks what the AI suggests, and sends the answer
back. By default it uses a **pretend AI** (`PA_PROVIDER=fake`), so it costs nothing and needs no
internet; you can also switch it to Google Gemini's free tier (`PA_PROVIDER=gemini`, D-046).

How it fits together: [`docs/05-ARCHITECTURE.md`](../docs/05-ARCHITECTURE.md).

---

## Start here (Windows)

Every command goes in **PowerShell**. Paste one box at a time and press Enter.

### 1. Get the latest code

If your copy of the project is somewhere else (for example `$HOME\Hayz` or `$HOME\Desktop\projects\PROJECTX`), use that folder in
place of `$HOME\Desktop\projects\Hayz` everywhere below.

```powershell
cd $HOME\Desktop\projects\Hayz
```

```powershell
git pull
```

```powershell
cd backend
```

### 2. One-time setup

Create a private Python space for this project (the `.venv` folder), switch it on, and install the
packages:

```powershell
py -3.14 -m venv .venv
```

Python 3.15 works too: type `py -3.15` instead if that is the one installed.

```powershell
.\.venv\Scripts\Activate.ps1
```

```powershell
py -m pip install -r requirements.txt
```

When it is switched on, your prompt starts with `(.venv)`.

### 3. Check everything works

```powershell
py -m pytest
```

You should see a line ending in `passed` and no `failed`. This takes a few seconds and needs no
internet.

### 4. Start the server

```powershell
py -m uvicorn app.main:app --host 127.0.0.1 --port 8000 --no-server-header
```

Leave this window open: the server runs until you press **Ctrl+C** here.

### 5. Try it in your browser

Open <http://127.0.0.1:8000/docs>. Each grey box is one thing the server can do. Click a box, then
**Try it out**, then **Execute**.

1. **`GET /v1/health`** should answer `{"status": "ok"}`.
2. **Make a pairing code.** Open a *second* PowerShell window and run:

   ```powershell
   cd $HOME\Desktop\projects\Hayz\backend
   ```

   ```powershell
   .\.venv\Scripts\Activate.ps1
   ```

   ```powershell
   py -m app.cli pair
   ```

   It prints a code like `ABCD-EFGH`, valid for 10 minutes.
3. **`POST /v1/pair`**: replace the example code with yours and Execute. Copy the `token` it returns.
   It is shown only once.
4. Click **Authorize** (top right), paste the token, click Authorize, then Close.
5. **`POST /v1/chat`**: put the time now in `client_time` (for example
   `2026-11-28T18:00:00+05:30`) and Execute. You should get `"reply": "Fake reply: ..."`.
6. **`POST /v1/unpair`** signs the token out. Try chat again: it now answers `unauthorized`.

That is the whole backend working.

### Every day after that

Open PowerShell, then:

```powershell
cd $HOME\Desktop\projects\Hayz\backend
```

```powershell
.\.venv\Scripts\Activate.ps1
```

```powershell
py -m uvicorn app.main:app --host 127.0.0.1 --port 8000 --no-server-header
```

After a `git pull` that changes `requirements.txt`, run the install command from step 2 again.

### If something goes wrong

| What you see | What to do |
|--------------|------------|
| `running scripts is disabled on this system` | Run `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned`, answer `Y`, then activate again |
| `No suitable Python runtime found` or `py` not found | Install Python 3.14 from python.org and tick "Add to PATH" |
| `No module named fastapi` (or uvicorn, pytest) | The `.venv` is not switched on. Run the `Activate.ps1` line, then try again |
| `Backend settings are invalid:` | Your `.env` has a typo. The message names the setting. Fix it, or delete `.env` to use the defaults |
| `address already in use` / `[Errno 10048]` | The server is already running in another window. Use that one, or press Ctrl+C there first |
| The browser can't open `127.0.0.1:8000` | The server window was closed or stopped. Start it again (step 4) |
| Chat answers `unauthorized` | Pair again (steps 2 to 4). Pairing again signs out the old token |
| Pairing says the code is wrong or expired | Make a new code. Each code works once, for 10 minutes, with 5 tries |
| Chat answers `rate_limited` | More than 20 messages a minute. Wait the `retry_after` seconds |
| You want a clean start | Stop the server and delete `projectx.db` in this folder. It holds only pairing data |

---

## Reference

### Settings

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

### The real AI (Google Gemini, free tier)

1. Get a free key at <https://aistudio.google.com/apikey> (you must be 18 or older).
2. In `.env`, set `PA_GEMINI_API_KEY=` to your key and `PA_PROVIDER=gemini`. Never share the file.
3. Stop the server (**Ctrl+C**) and start it again.

On the free tier Google may use what you send to improve its products, and people may read it. The
model is `PA_GEMINI_MODEL` (default `gemini-3.5-flash-lite`, the quickest when tried). If replies fail, the server window says why,
for example `HTTP 403` for a key that is not accepted. Set `PA_PROVIDER=fake` to go back.

### The pretend AI

With `PA_PROVIDER=fake` (the default) the backend uses a pretend AI that costs nothing and needs no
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

### What the AI may suggest

The AI can only *suggest* actions. `app/tools/` lists the ten allowed ones (open an app, alarm,
timer, reminder, note, directions, calendar event, call, SMS, WhatsApp) with strict rules for each
value. Before anything reaches the phone, the checker drops a suggestion that:

- is not on the list (for example "delete notes" or "make a payment"),
- has a missing, extra or wrong-type value, or text that is too long,
- has a reminder or event time that is already past (judged by the phone's clock),
- is beyond the third one in a reply.

The phone checks again and asks you before acting.

### Pairing commands

Only a paired device can use the backend. `py -m app.cli pair` makes a code that works once, for 10
minutes, with 5 tries. Pairing a new phone signs out the one paired before (one device, D-027).
Other commands:

```powershell
py -m app.cli devices
```

```powershell
py -m app.cli revoke 1
```

Use `revoke` with the number from `devices` if the phone is lost. The database file
`projectx.db` lives in this folder, holds only hashes, and is ignored by Git.

### Chat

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

### Errors and limits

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

### Running the tests

`py -m pytest` runs everything. Add `-q` for shorter output, or `-k chat` to run only tests with
"chat" in their name. Tests use a fresh temporary database and never touch `projectx.db`.

### Layout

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
    providers/      the AI connector: base.py (shape), fake.py, gemini.py, provider_manager.py
    tools/          the allowed actions (schemas.py) and their checker (validator.py)
  tests/            pytest tests (no internet needed)
  requirements.txt  exact package versions
```
