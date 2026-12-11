// The Worker answers like the laptop server (backend/tests). Run: npm test (in worker/).
import assert from "node:assert/strict";
import { beforeEach, test } from "node:test";

import { createPairingCode, handle, hashSecret, loadSettings, trimContext } from "../src/index.js";
import { resetFakeProvider } from "../src/providers.js";
import { makeD1 } from "./d1.mjs";

const BASE = "https://hayz.example.workers.dev";
let env;
let now;

beforeEach(() => {
  env = { DB: makeD1(), PA_RETRY_PAUSE_MS: "0" };
  now = Date.parse("2026-11-28T10:00:00Z");
  resetFakeProvider();
});

const deps = (extra = {}) => ({ now: () => now, ...extra });

async function call(method, path, { body, token, raw, headers = {}, env: e = env, extra } = {}) {
  const h = { ...headers };
  if (token) h.authorization = `Bearer ${token}`;
  const init = { method, headers: h };
  if (raw !== undefined) init.body = raw;
  else if (body !== undefined) {
    init.body = JSON.stringify(body);
    h["content-type"] = "application/json";
  }
  const res = await handle(new Request(BASE + path, init), e, deps(extra));
  const text = await res.text();
  return { status: res.status, headers: res.headers, json: text ? JSON.parse(text) : null };
}

async function pair() {
  const { code } = await createPairingCode(env.DB, loadSettings(env), now);
  const res = await call("POST", "/v1/pair", { body: { code } });
  assert.equal(res.status, 200);
  return res.json.token;
}

const chatBody = (over = {}) => ({
  messages: [{ role: "user", text: "Remind me at 6 to call home" }],
  client_time: "2026-11-28T17:00:00+05:30",
  request_id: "6f1c2b0e-8a4e-4d0b-9a63-2a7f8c2d1e55",
  ...over,
});

// ---- health, routes, errors

test("health says ok and nothing else", async () => {
  const res = await call("GET", "/v1/health");
  assert.deepEqual([res.status, res.json], [200, { status: "ok" }]);
});

test("unknown route and wrong method use the error format", async () => {
  assert.deepEqual((await call("GET", "/nope")).json, { error: { code: "invalid_request", message: "Not found" } });
  const wrong = await call("GET", "/v1/chat");
  assert.equal(wrong.status, 405);
  assert.equal(wrong.json.error.code, "invalid_request");
});

test("broken JSON is invalid_request", async () => {
  const res = await call("POST", "/v1/pair", { raw: "{not json", headers: { "content-type": "application/json" } });
  assert.deepEqual([res.status, res.json.error.message], [400, "Request body is not valid JSON"]);
});

test("bad settings give a plain 500 without details", async () => {
  const res = await call("POST", "/v1/pair", { body: { code: "x" }, env: { ...env, PA_PROVIDER: "nope" } });
  assert.deepEqual(res.json, { error: { code: "internal", message: "Something went wrong" } });
});

// ---- pairing

test("a valid code gives a token that opens protected routes, and only hashes are stored", async () => {
  const token = await pair();
  assert.match(token, /^[A-Za-z0-9_-]{43}$/);
  const row = env.DB.raw.prepare("SELECT token_hash FROM devices").get();
  assert.equal(row.token_hash, await hashSecret(token));
  assert.equal((await call("POST", "/v1/chat", { body: chatBody(), token })).status, 200);
});

test("codes are accepted in lower case with a dash", async () => {
  const { code } = await createPairingCode(env.DB, loadSettings(env), now);
  const res = await call("POST", "/v1/pair", { body: { code: `${code.slice(0, 4)}-${code.slice(4)}`.toLowerCase() } });
  assert.equal(res.status, 200);
});

test("codes are 8 readable letters and digits", async () => {
  for (let i = 0; i < 20; i++) {
    const { code } = await createPairingCode(env.DB, loadSettings(env), now);
    assert.match(code, /^[ABCDEFGHJKMNPQRSTUVWXYZ23456789]{8}$/);
  }
});

test("wrong, missing, expired and used codes are refused", async () => {
  assert.equal((await call("POST", "/v1/pair", { body: { code: "AAAA-AAAA" } })).status, 401);
  const { code } = await createPairingCode(env.DB, loadSettings(env), now);
  assert.equal((await call("POST", "/v1/pair", { body: { code: "AAAA-AAAA" } })).status, 401);
  now += 11 * 60000;
  assert.equal((await call("POST", "/v1/pair", { body: { code } })).status, 401);
  const fresh = (await createPairingCode(env.DB, loadSettings(env), now)).code;
  assert.equal((await call("POST", "/v1/pair", { body: { code: fresh } })).status, 200);
  assert.equal((await call("POST", "/v1/pair", { body: { code: fresh } })).status, 401);
});

test("the right code fails after 5 wrong tries, but works on the last allowed one", async () => {
  let { code } = await createPairingCode(env.DB, loadSettings(env), now);
  for (let i = 0; i < 4; i++) await call("POST", "/v1/pair", { body: { code: "AAAAAAAA" } });
  assert.equal((await call("POST", "/v1/pair", { body: { code } })).status, 200);
  ({ code } = await createPairingCode(env.DB, loadSettings(env), now));
  for (let i = 0; i < 5; i++) await call("POST", "/v1/pair", { body: { code: "AAAAAAAA" } });
  assert.equal((await call("POST", "/v1/pair", { body: { code } })).status, 401);
});

test("a new code cancels the old one", async () => {
  const old = (await createPairingCode(env.DB, loadSettings(env), now)).code;
  await createPairingCode(env.DB, loadSettings(env), now);
  assert.equal((await call("POST", "/v1/pair", { body: { code: old } })).status, 401);
});

test("extra fields are refused and hostile strings do nothing", async () => {
  const extra = await call("POST", "/v1/pair", { body: { code: "x", admin: true } });
  assert.deepEqual([extra.status, extra.json.error.message], [400, "Unknown field: admin"]);
  for (const hostile of ["' OR '1'='1", "x'); DROP TABLE devices;--"]) {
    assert.ok([400, 401].includes((await call("POST", "/v1/pair", { body: { code: hostile } })).status));
  }
  assert.equal(env.DB.raw.prepare("SELECT COUNT(*) AS n FROM devices").get().n, 0);
});

test("protected routes refuse a missing or wrong token", async () => {
  for (const headers of [{}, { authorization: "Bearer nope" }, { authorization: "Basic abc" }, { authorization: "Bearer" }]) {
    const res = await call("POST", "/v1/chat", { body: chatBody(), headers });
    assert.equal(res.status, 401);
    assert.equal(res.headers.get("www-authenticate"), "Bearer");
  }
});

test("unpair revokes the token, and pairing a new phone signs out the old one", async () => {
  const first = await pair();
  const second = await pair();
  assert.equal((await call("POST", "/v1/chat", { body: chatBody(), token: first })).status, 401);
  assert.deepEqual((await call("POST", "/v1/unpair", { raw: "", token: second })).json, { status: "unpaired" });
  assert.equal((await call("POST", "/v1/chat", { body: chatBody(), token: second })).status, 401);
});

// ---- chat

test("the reply matches the contract", async () => {
  const token = await pair();
  const res = await call("POST", "/v1/chat", { body: chatBody(), token });
  assert.deepEqual(res.json, { reply: "Fake reply: Remind me at 6 to call home", actions: [], provider: "fake" });
});

test("a suggested action comes back checked", async () => {
  const token = await pair();
  const res = await call("POST", "/v1/chat", { body: chatBody(), token, env: { ...env, PA_FAKE_BEHAVIOUR: "action" } });
  assert.deepEqual(res.json.actions, [{ id: "a1", tool: "set_timer", args: { seconds: 300, label: "Fake timer" } }]);
});

test("malformed chat requests are refused without echoing values", async () => {
  const token = await pair();
  const cases = [
    { messages: [] },
    { messages: [{ role: "system", text: "hi" }] },
    { messages: [{ role: "user", text: "" }] },
    { messages: [{ role: "user", text: 5 }] },
    { messages: [{ role: "assistant", text: "hi" }] },
    { client_time: "2026-11-28T17:00:00" },
    { client_time: 1796000000 },
    { request_id: "not-a-uuid" },
    { extra: "secret-value" },
  ];
  for (const change of cases) {
    const res = await call("POST", "/v1/chat", { body: chatBody(change), token });
    assert.equal(res.status, 400, JSON.stringify(change));
    assert.ok(!res.json.error.message.includes("secret-value"));
  }
});

test("a message over 4000 characters is refused, counting characters not bytes", async () => {
  const token = await pair();
  const long = await call("POST", "/v1/chat", { body: chatBody({ messages: [{ role: "user", text: "a".repeat(4001) }] }), token });
  assert.deepEqual([long.status, long.json.error.message], [400, "Message 0 is longer than 4000 characters"]);
  const cats = await call("POST", "/v1/chat", { body: chatBody({ messages: [{ role: "user", text: "😺".repeat(4000) }] }), token });
  assert.equal(cats.status, 200);
});

test("provider errors reach the phone as codes", async () => {
  const token = await pair();
  const expect = {
    down: [503, "provider_unavailable"],
    quota: [503, "provider_quota"],
    blocked: [422, "provider_blocked"],
  };
  for (const [behaviour, [status, code]] of Object.entries(expect)) {
    const res = await call("POST", "/v1/chat", { body: chatBody(), token, env: { ...env, PA_FAKE_BEHAVIOUR: behaviour } });
    assert.deepEqual([res.status, res.json.error.code], [status, code], behaviour);
  }
});

test("a timeout is provider_unavailable, and a flaky provider recovers on the retry", async () => {
  const token = await pair();
  const slow = await call("POST", "/v1/chat", {
    body: chatBody(),
    token,
    env: { ...env, PA_FAKE_BEHAVIOUR: "timeout", PA_PROVIDER_TIMEOUT_SECONDS: "0.05", PA_PROVIDER_RETRIES: "0" },
  });
  assert.deepEqual([slow.status, slow.json.error.code], [503, "provider_unavailable"]);
  resetFakeProvider();
  const flaky = await call("POST", "/v1/chat", { body: chatBody(), token, env: { ...env, PA_FAKE_BEHAVIOUR: "flaky" } });
  assert.equal(flaky.status, 200);
});

test("gemini without a key is reported, not crashed", async () => {
  const token = await pair();
  const res = await call("POST", "/v1/chat", { body: chatBody(), token, env: { ...env, PA_PROVIDER: "gemini" } });
  assert.deepEqual([res.status, res.json.error.message], [503, "AI isn't set up correctly. Check the backend."]);
});

test("gemini gets the tools, instructions and trimmed context, and bad suggestions are dropped", async () => {
  const token = await pair();
  let sent;
  const fakeFetch = async (url, init) => {
    sent = { url, headers: init.headers, body: JSON.parse(init.body) };
    return new Response(
      JSON.stringify({
        candidates: [
          {
            content: {
              parts: [
                { text: "Thinking...", thought: true },
                { text: "Here's the reminder." },
                { functionCall: { name: "create_reminder", args: { text: " Call home ", at: "2026-11-28T18:00:00+05:30" } } },
                { functionCall: { name: "make_payment", args: {} } },
                { functionCall: { name: "create_reminder", args: { text: "Too late", at: "2026-11-28T16:00:00+05:30" } } },
              ],
            },
          },
        ],
      }),
      { status: 200 },
    );
  };
  const res = await call("POST", "/v1/chat", {
    body: chatBody({ messages: [{ role: "assistant", text: "Earlier" }, { role: "user", text: "Remind me at 6 to call home" }] }),
    token,
    env: { ...env, PA_PROVIDER: "gemini", PA_GEMINI_API_KEY: "test-key" },
    extra: { fetch: fakeFetch },
  });
  assert.equal(res.status, 200);
  assert.deepEqual(res.json, {
    reply: "Here's the reminder.",
    actions: [{ id: "a1", tool: "create_reminder", args: { text: "Call home", at: "2026-11-28T18:00:00+05:30" } }],
    provider: "gemini",
  });
  assert.match(sent.url, /models\/gemini-3\.5-flash-lite:generateContent$/);
  assert.equal(sent.headers["x-goog-api-key"], "test-key");
  assert.equal(sent.body.contents.length, 1); // the assistant can't speak first
  assert.equal(sent.body.tools[0].functionDeclarations.length, 10);
  assert.match(sent.body.systemInstruction.parts[0].text, /current local time is 2026-11-28T17:00:00\+05:30/);
});

test("trim keeps the newest messages within both limits, and always the latest", () => {
  const msgs = ["aaaa", "bbbb", "cccc"].map((text) => ({ role: "user", text }));
  assert.deepEqual(trimContext(msgs, 2, 100).map((m) => m.text), ["bbbb", "cccc"]);
  assert.deepEqual(trimContext(msgs, 10, 9).map((m) => m.text), ["bbbb", "cccc"]);
  assert.deepEqual(trimContext([{ role: "user", text: "x".repeat(50) }], 10, 5).length, 1);
});

test("photos: the fake AI sees one, fakes and oversized ones are refused", async () => {
  const token = await pair();
  const png = Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 1, 2, 3, 4]).toString("base64");
  const ok = await call("POST", "/v1/chat", { body: chatBody({ image: { mime_type: "image/png", data: png } }), token });
  assert.match(ok.json.reply, /\(photo, 12 bytes\)$/);
  const liar = await call("POST", "/v1/chat", { body: chatBody({ image: { mime_type: "image/jpeg", data: png } }), token });
  assert.deepEqual([liar.status, liar.json.error.message], [400, "The photo is not the kind it says it is"]);
  const big = await call("POST", "/v1/chat", {
    body: chatBody({ image: { mime_type: "image/png", data: png } }),
    token,
    env: { ...env, PA_MAX_PHOTO_BYTES: "8" },
  });
  assert.equal(big.status, 400);
  const notB64 = await call("POST", "/v1/chat", { body: chatBody({ image: { mime_type: "image/png", data: "!!!!" } }), token });
  assert.deepEqual([notB64.status, notB64.json.error.message], [400, "The photo is not valid base64"]);
});

// ---- limits

test("bodies over the limit are refused, even without or with a lying length header", async () => {
  const token = await pair();
  const big = JSON.stringify({ code: "x".repeat(70 * 1024) });
  const res = await call("POST", "/v1/pair", { raw: big, headers: { "content-type": "application/json" } });
  assert.deepEqual([res.status, res.json.error.message], [413, "Request body is too large"]);
  const stream = new ReadableStream({
    start(c) {
      c.enqueue(new TextEncoder().encode(big));
      c.close();
    },
  });
  const r2 = await handle(new Request(BASE + "/v1/pair", { method: "POST", body: stream, duplex: "half" }), env, deps());
  assert.equal(r2.status, 413);
  // Chat alone takes larger bodies (one photo).
  const many = Array.from({ length: 21 }, () => ({ role: "user", text: "x".repeat(3500) }));
  const chatSized = await call("POST", "/v1/chat", { body: chatBody({ messages: many }), token });
  assert.equal(chatSized.status, 200);
});

test("over 20 a minute gives 429 with retry_after, and the window slides", async () => {
  env.PA_TOTAL_REQUESTS_PER_MINUTE = "100";
  const token = await pair();
  for (let i = 0; i < 20; i++) assert.equal((await call("POST", "/v1/chat", { body: chatBody(), token })).status, 200);
  const res = await call("POST", "/v1/chat", { body: chatBody(), token });
  assert.equal(res.status, 429);
  assert.equal(res.json.error.retry_after, 60);
  assert.equal(res.headers.get("retry-after"), "60");
  now += 60001;
  assert.equal((await call("POST", "/v1/chat", { body: chatBody(), token })).status, 200);
});

test("over 200 a day gives 429 until midnight UTC, without using minute slots", async () => {
  const token = await pair();
  env.DB.raw.prepare("INSERT INTO usage (device_id, day, count) VALUES (1, '2026-11-28', 200)").run();
  const res = await call("POST", "/v1/chat", { body: chatBody(), token });
  assert.equal(res.status, 429);
  assert.equal(res.json.error.retry_after, 14 * 3600);
  assert.equal(env.DB.raw.prepare("SELECT COUNT(*) AS n FROM minute_hits").get().n, 0);
  now = Date.parse("2026-11-29T00:00:01Z");
  assert.equal((await call("POST", "/v1/chat", { body: chatBody(), token })).status, 200);
});

test("strangers are refused before anything is counted", async () => {
  await call("POST", "/v1/chat", { body: chatBody(), token: "stranger" });
  assert.equal(env.DB.raw.prepare("SELECT COUNT(*) AS n FROM minute_hits").get().n, 0);
  assert.equal(env.DB.raw.prepare("SELECT COUNT(*) AS n FROM usage").get().n, 0);
});
