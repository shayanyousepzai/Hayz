// Signing in with Google or email (Firebase), and the limits for everyone together (D-066).
import assert from "node:assert/strict";
import { beforeEach, test } from "node:test";

import { forgetFirebaseKeys, verifyFirebaseToken } from "../src/firebase.js";
import { EVERYONE_BUSY, EVERYONE_DONE, handle } from "../src/index.js";
import { makeD1 } from "./d1.mjs";

const PROJECT = "hayz-test";
const BASE = "https://hayz.example.workers.dev";
const { publicKey, privateKey } = await crypto.subtle.generateKey(
  { name: "RSASSA-PKCS1-v1_5", modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]), hash: "SHA-256" },
  true,
  ["sign", "verify"],
);
const otherKeys = await crypto.subtle.generateKey(
  { name: "RSASSA-PKCS1-v1_5", modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]), hash: "SHA-256" },
  true,
  ["sign", "verify"],
);
const jwk = { ...(await crypto.subtle.exportKey("jwk", publicKey)), kid: "k1", alg: "RS256", use: "sig" };

let env;
let now;
let keyFetches;
const fakeFetch = async (url) => {
  keyFetches += 1;
  assert.match(String(url), /securetoken@system\.gserviceaccount\.com$/);
  return new Response(JSON.stringify({ keys: [jwk] }), { headers: { "cache-control": "public, max-age=3600" } });
};

beforeEach(() => {
  env = { DB: makeD1(), PA_FIREBASE_PROJECT_ID: PROJECT, PA_RETRY_PAUSE_MS: "0" };
  now = Date.parse("2026-12-11T16:00:00Z");
  keyFetches = 0;
  forgetFirebaseKeys();
});

const b64url = (bytes) => Buffer.from(bytes).toString("base64url");

async function idToken(over = {}, { key = privateKey, kid = "k1", alg = "RS256" } = {}) {
  const t = Math.floor(now / 1000);
  const claims = {
    iss: `https://securetoken.google.com/${PROJECT}`,
    aud: PROJECT,
    sub: "user-1",
    iat: t - 10,
    exp: t + 3600,
    auth_time: t - 10,
    email: "person@example.com",
    email_verified: true,
    firebase: { sign_in_provider: "google.com" },
    ...over,
  };
  const head = b64url(Buffer.from(JSON.stringify({ alg, kid, typ: "JWT" })));
  const body = b64url(Buffer.from(JSON.stringify(claims)));
  const sig = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(`${head}.${body}`));
  return `${head}.${body}.${b64url(new Uint8Array(sig))}`;
}

async function call(method, path, { body, token, e = env } = {}) {
  const headers = { "content-type": "application/json" };
  if (token) headers.authorization = `Bearer ${token}`;
  const res = await handle(new Request(BASE + path, { method, headers, body: body ? JSON.stringify(body) : undefined }), e, {
    now: () => now,
    fetch: fakeFetch,
  });
  return { status: res.status, json: await res.json() };
}

const signIn = async (over = {}) => call("POST", "/v1/auth/firebase", { body: { id_token: await idToken(over) } });

const chatBody = {
  messages: [{ role: "user", text: "hi" }],
  client_time: "2026-12-11T21:30:00+05:30",
  request_id: "6f1c2b0e-8a4e-4d0b-9a63-2a7f8c2d1e55",
};

test("a Google sign-in gives a key that opens chat, and the person is remembered", async () => {
  const res = await signIn();
  assert.equal(res.status, 200);
  assert.match(res.json.token, /^[A-Za-z0-9_-]{43}$/);
  const chat = await call("POST", "/v1/chat", { body: chatBody, token: res.json.token });
  assert.equal(chat.status, 200);
  const user = env.DB.raw.prepare("SELECT uid, email, provider FROM users").get();
  assert.deepEqual({ ...user }, { uid: "user-1", email: "person@example.com", provider: "google.com" });
});

test("an email account works only once its address is verified", async () => {
  assert.equal((await signIn({ firebase: { sign_in_provider: "password" }, email_verified: false })).status, 401);
  assert.equal((await signIn({ firebase: { sign_in_provider: "password" }, email_verified: true })).status, 200);
});

test("bad tokens are refused", async () => {
  const t = Math.floor(now / 1000);
  const bad = [
    await idToken({ aud: "someone-else" }),
    await idToken({ iss: "https://securetoken.google.com/someone-else" }),
    await idToken({ exp: t - 1 }),
    await idToken({ iat: t + 3600 }),
    await idToken({ sub: "" }),
    await idToken({ firebase: { sign_in_provider: "anonymous" } }),
    await idToken({}, { key: otherKeys.privateKey }),
    await idToken({}, { kid: "unknown" }),
    await idToken({}, { alg: "HS256" }),
    "not.a.token",
    "abc",
  ];
  for (const id_token of bad) {
    const res = await call("POST", "/v1/auth/firebase", { body: { id_token } });
    assert.equal(res.status, 401, id_token.slice(0, 40));
    assert.equal(res.json.error.code, "unauthorized");
  }
});

test("Google's keys are fetched once and kept", async () => {
  await signIn();
  await signIn({ sub: "user-2" });
  assert.equal(keyFetches, 1);
});

test("without a Firebase project the server says sign-in isn't set up", async () => {
  const res = await call("POST", "/v1/auth/firebase", { body: { id_token: await idToken() }, e: { DB: env.DB } });
  assert.deepEqual([res.status, res.json.error.message], [503, "Sign-in isn't set up on the server yet."]);
});

test("each person keeps their newest 3 phones, and pairing the owner's phone signs out no one else", async () => {
  const keys = [];
  for (let i = 0; i < 4; i++) keys.push((await signIn()).json.token);
  assert.equal((await call("POST", "/v1/chat", { body: chatBody, token: keys[0] })).status, 401);
  assert.equal((await call("POST", "/v1/chat", { body: chatBody, token: keys[3] })).status, 200);
  // Owner pairs with a code.
  env.DB.raw.prepare("INSERT INTO pairing_codes (code_hash, expires_at) VALUES (?, ?)").run(
    Buffer.from(await crypto.subtle.digest("SHA-256", new TextEncoder().encode("ABCDEFGH"))).toString("hex"),
    "2026-12-11T16:10:00+00:00",
  );
  assert.equal((await call("POST", "/v1/pair", { body: { code: "ABCD-EFGH" } })).status, 200);
  assert.equal((await call("POST", "/v1/chat", { body: chatBody, token: keys[3] })).status, 200);
});

test("a blocked person is refused", async () => {
  const { token } = (await signIn()).json;
  env.DB.raw.prepare("UPDATE users SET blocked = 1").run();
  assert.equal((await call("POST", "/v1/chat", { body: chatBody, token })).status, 401);
  assert.equal((await signIn()).status, 401);
});

test("a signed-in person gets 10 a minute and 50 a day", async () => {
  const { token } = (await signIn()).json;
  for (let i = 0; i < 10; i++) assert.equal((await call("POST", "/v1/chat", { body: chatBody, token })).status, 200);
  assert.equal((await call("POST", "/v1/chat", { body: chatBody, token })).status, 429);
  env.DB.raw.prepare("UPDATE usage SET count = 50").run();
  now += 61000;
  const res = await call("POST", "/v1/chat", { body: chatBody, token });
  assert.deepEqual([res.status, res.json.error.message], [429, "Too many requests"]);
});

test("everyone together gets 12 a minute and 300 a day", async () => {
  const tokens = [];
  for (let i = 0; i < 3; i++) tokens.push((await signIn({ sub: `user-${i}` })).json.token);
  for (let i = 0; i < 12; i++) {
    assert.equal((await call("POST", "/v1/chat", { body: chatBody, token: tokens[i % 3] })).status, 200);
  }
  const busy = await call("POST", "/v1/chat", { body: chatBody, token: tokens[0] });
  assert.deepEqual([busy.status, busy.json.error.message], [429, EVERYONE_BUSY]);
  now += 61000;
  env.DB.raw.prepare("UPDATE total_usage SET count = 300").run();
  const done = await call("POST", "/v1/chat", { body: chatBody, token: tokens[1] });
  assert.deepEqual([done.status, done.json.error.message], [429, EVERYONE_DONE]);
  // The refused chat used up nothing of that person's own day.
  assert.equal(env.DB.raw.prepare("SELECT SUM(count) AS n FROM usage").get().n, 12);
});

test("at most 20 new accounts a day; people already known can still sign in", async () => {
  for (let i = 0; i < 20; i++) assert.equal((await signIn({ sub: `new-${i}` })).status, 200);
  const res = await signIn({ sub: "new-21" });
  assert.equal(res.status, 429);
  assert.equal((await signIn({ sub: "new-3" })).status, 200);
  now += 24 * 3600 * 1000;
  assert.equal((await signIn({ sub: "new-21" })).status, 200);
});

test("the token checker accepts a good token directly", async () => {
  const person = await verifyFirebaseToken(await idToken(), PROJECT, { fetchImpl: fakeFetch, nowMs: now });
  assert.deepEqual(person, { uid: "user-1", email: "person@example.com", provider: "google.com" });
});
