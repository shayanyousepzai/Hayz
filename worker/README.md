# Hayz server on Cloudflare

The Hayz server, running online on Cloudflare's free plan, so the phone apps work without your PC.

**Address:** `https://hayz.shayanyousufzaiwork.workers.dev`

It answers exactly like the laptop server in [`backend/`](../backend/README.md): the same four
routes (`/v1/health`, `/v1/pair`, `/v1/unpair`, `/v1/chat`), the same replies, errors, limits and
action checks. Decision: D-065.

| Part | Where it lives |
|------|----------------|
| The code | `worker/src/` (JavaScript, no extra packages) |
| The data | A Cloudflare D1 database named `hayz` (same tables as `projectx.db`, plus `minute_hits`) |
| Settings | Cloudflare dashboard → Workers & Pages → `hayz` → Settings → Variables and Secrets |
| The Gemini key | The same place, as a **Secret**. Never in this folder, Git or chat |

---

## Use it from the phone

1. **Put the address in the app.** Android or iPhone: **Profile → Connection → Advanced**, type
   `https://hayz.shayanyousufzaiwork.workers.dev`.
2. **Get a pairing code.** There is no laptop command here: ask Claude in the hayz chat for a
   pairing code. It works once, for 10 minutes, with 5 tries.
3. Type the code in the app. Pairing a new phone signs out the one paired before (D-027).

## Switch on the real AI (Gemini)

Until you do this, chat answers with the pretend AI (`Fake reply: ...`), which costs nothing.

1. Get a free key at <https://aistudio.google.com/apikey>.
2. Open the Cloudflare dashboard → **Workers & Pages** → **hayz** → **Settings** →
   **Variables and Secrets** → **Add**:
   - Type **Secret**, name `PA_GEMINI_API_KEY`, value: your key.
   - Type **Text**, name `PA_PROVIDER`, value: `gemini`.
3. Press **Deploy**. Chat now uses Gemini. Set `PA_PROVIDER` back to `fake` to switch it off.

Every other `PA_` setting from `backend/.env.example` works here too, added the same way as **Text**.

## Free plan limits

100,000 requests a day for the Worker, far above Hayz's own limits of 20 chats a minute and 200 a
day. Waiting for Gemini does not count toward the Worker's 10 ms computing limit.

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
