# Hayz server on Cloudflare

The Hayz server, running online on Cloudflare's free plan, so the phone apps work without your PC.

**Address:** `https://hayz.shayanyousufzaiwork.workers.dev`

It answers like the laptop server in [`backend/`](../backend/README.md): the same routes
(`/v1/health`, `/v1/pair`, `/v1/unpair`, `/v1/chat`), replies, errors and action checks
(D-065). It also lets people sign in with Google or email (`/v1/auth/firebase`, D-066).

| Part | Where it lives |
|------|----------------|
| The code | `worker/src/` (JavaScript, no extra packages) |
| The data | A Cloudflare D1 database named `hayz`: the tables of `projectx.db`, plus `users`, `minute_hits` and `total_usage` |
| Settings | Cloudflare dashboard → Workers & Pages → `hayz` → Settings → Variables and Secrets |
| The Gemini key | The same place, as a **Secret**. Never in this folder, Git or chat |

---

## Use it from the phone

New Android installs use this address already and open on **Sign in** (Google or email). For that,
do the one-time Firebase setup in [`android/README.md`](../android/README.md), then add
`PA_FIREBASE_PROJECT_ID` here (below). Until then, sign-in answers "isn't set up yet".

The iPhone app and older Android builds use a one-time pairing code instead: put the address in
**Profile → Connection → Advanced**, then ask Claude in the hayz chat for a code (it works once,
for 10 minutes, with 5 tries).

## Limits (D-066)

Kept under Gemini's free limits, because anyone with the app can sign in. Change any of them in the
dashboard (below) as **Text**.

| Setting | Default | What it limits |
|---------|---------|----------------|
| `PA_USER_REQUESTS_PER_MINUTE` | 10 | Chats a minute for each signed-in person |
| `PA_USER_REQUESTS_PER_DAY` | 50 | Chats a day for each signed-in person |
| `PA_TOTAL_REQUESTS_PER_MINUTE` | 12 | Chats a minute for everyone together |
| `PA_TOTAL_REQUESTS_PER_DAY` | 300 | Chats a day for everyone together |
| `PA_NEW_USERS_PER_DAY` | 20 | New accounts a day |
| `PA_DEVICES_PER_USER` | 3 | Phones each person can be signed in on |

Days reset at midnight UTC (5:30 AM in India). To stop one account, set `blocked` to 1 for it in
the `users` table (Cloudflare dashboard → D1 → hayz → Console).

## Switch on the real AI (Gemini)

Until you do this, chat answers with the pretend AI (`Fake reply: ...`), which costs nothing.

1. Get a free key at <https://aistudio.google.com/apikey>.
2. Open the Cloudflare dashboard → **Workers & Pages** → **hayz** → **Settings** →
   **Variables and Secrets** → **Add**:
   - Type **Secret**, name `PA_GEMINI_API_KEY`, value: your key.
   - Type **Text**, name `PA_PROVIDER`, value: `gemini`.
   - Type **Text**, name `PA_FIREBASE_PROJECT_ID`, value: your Firebase Project ID (for sign-in).
3. Press **Deploy**. Chat now uses Gemini. Set `PA_PROVIDER` back to `fake` to switch it off.

Every other `PA_` setting from `backend/.env.example` works here too, added the same way as **Text**.

## Free plan limits

100,000 requests a day for the Worker, far above Hayz's own limits above. Waiting for Gemini does not count toward the Worker's 10 ms computing limit.

## Changing the code

The laptop server stays the reference. When you change chat, pairing or the action rules in
`backend/`, change `worker/src/` the same way.

```
cd worker
npm test
```

`npm test` runs the Worker's own tests. If the backend's Python packages are installed (backend
README step 2, `.venv` switched on), it also runs the action checker of both servers on the same
cases and fails if they disagree. `src/tool-definitions.js` is made from `backend/app/tools/schemas.py`;
the same test fails if they drift apart.

### Deploy a new version from your PC

Needs Node.js. Wrangler opens a browser to sign in to Cloudflare the first time.

```
cd worker
npx wrangler deploy
```

Your dashboard settings and the Gemini secret stay as they are (`keep_vars` in `wrangler.jsonc`).
