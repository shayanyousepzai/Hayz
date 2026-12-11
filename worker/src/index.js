// Hayz server for Cloudflare Workers. Same API as the laptop server in backend/ (architecture §5):
//
//   GET  /v1/health   POST /v1/pair   POST /v1/unpair   POST /v1/chat
//
// Data lives in a D1 database (binding DB) with the same tables as the laptop's projectx.db.
// People sign in with Google or with their email (Firebase Authentication, D-066):
//
//   POST /v1/auth/firebase   swaps a Firebase ID token for this server's own key
//
// The owner's phone can still pair with a one-time code (D-027).
// Settings are Worker variables with the same PA_ names as backend/.env. The Gemini key is a
// Worker secret, set in the Cloudflare dashboard, never in this code or in Git.

import { TokenError, verifyFirebaseToken } from "./firebase.js";
import { buildInstructions } from "./instructions.js";
import { buildProvider, generateWithRetry, ProviderError } from "./providers.js";
import { formatIso, parseAwareTime } from "./times.js";
import { TOOL_DEFINITIONS } from "./tool-definitions.js";
import { checkActions } from "./tools.js";

// ---------------------------------------------------------------- settings

const DEFAULTS = {
  PA_PROVIDER: "fake",
  PA_FAKE_BEHAVIOUR: "reply",
  PA_GEMINI_MODEL: "gemini-3.5-flash-lite",
  PA_PROVIDER_TIMEOUT_SECONDS: "30",
  PA_PROVIDER_RETRIES: "1",
  PA_REQUESTS_PER_MINUTE: "20",
  PA_REQUESTS_PER_DAY: "200",
  PA_MAX_MESSAGE_CHARS: "4000",
  PA_MAX_CONTEXT_MESSAGES: "20",
  PA_MAX_CONTEXT_CHARS: "12000",
  PA_MAX_BODY_BYTES: String(64 * 1024),
  PA_MAX_PHOTO_BYTES: String(1024 * 1024),
  PA_MAX_CHAT_BODY_BYTES: String(1536 * 1024),
  PA_MAX_ACTIONS: "3",
  PA_PAIRING_CODE_MINUTES: "10",
  PA_PAIRING_CODE_ATTEMPTS: "5",
  // Signed-in people (D-066). Kept under Gemini's free limits (about 15 a minute, 500 a day for
  // Flash-Lite on 2026-12-11), because a chat can make two Gemini calls when the first one fails.
  PA_USER_REQUESTS_PER_MINUTE: "10",
  PA_USER_REQUESTS_PER_DAY: "50",
  PA_TOTAL_REQUESTS_PER_MINUTE: "12",
  PA_TOTAL_REQUESTS_PER_DAY: "300",
  PA_NEW_USERS_PER_DAY: "20",
  PA_DEVICES_PER_USER: "3",
};

class ConfigError extends Error {}

function number(env, name, { low, high, whole = true, above = false }) {
  const raw = env[name] ?? DEFAULTS[name];
  const value = Number(raw);
  const ok =
    String(raw).trim() !== "" &&
    Number.isFinite(value) &&
    (!whole || Number.isInteger(value)) &&
    (above ? value > low : value >= low) &&
    (high === undefined || value <= high);
  if (!ok) throw new ConfigError(name);
  return value;
}

export function loadSettings(env) {
  const provider = env.PA_PROVIDER ?? DEFAULTS.PA_PROVIDER;
  const fakeBehaviour = env.PA_FAKE_BEHAVIOUR ?? DEFAULTS.PA_FAKE_BEHAVIOUR;
  const geminiModel = env.PA_GEMINI_MODEL ?? DEFAULTS.PA_GEMINI_MODEL;
  if (!["fake", "gemini"].includes(provider)) throw new ConfigError("PA_PROVIDER");
  if (!["reply", "action", "timeout", "down", "quota", "blocked", "flaky"].includes(fakeBehaviour)) {
    throw new ConfigError("PA_FAKE_BEHAVIOUR");
  }
  if (!/^gemini-[a-z0-9.-]+$/.test(geminiModel) || geminiModel.length > 60) throw new ConfigError("PA_GEMINI_MODEL");
  const s = {
    provider,
    fakeBehaviour,
    geminiModel,
    geminiApiKey: (env.PA_GEMINI_API_KEY || "").trim(),
    timeoutMs: number(env, "PA_PROVIDER_TIMEOUT_SECONDS", { low: 0, high: 120, whole: false, above: true }) * 1000,
    retries: number(env, "PA_PROVIDER_RETRIES", { low: 0, high: 3 }),
    perMinute: number(env, "PA_REQUESTS_PER_MINUTE", { low: 0, above: true }),
    perDay: number(env, "PA_REQUESTS_PER_DAY", { low: 0, above: true }),
    maxMessageChars: number(env, "PA_MAX_MESSAGE_CHARS", { low: 0, above: true }),
    maxContextMessages: number(env, "PA_MAX_CONTEXT_MESSAGES", { low: 0, above: true }),
    maxContextChars: number(env, "PA_MAX_CONTEXT_CHARS", { low: 0, above: true }),
    maxBodyBytes: number(env, "PA_MAX_BODY_BYTES", { low: 0, above: true }),
    maxPhotoBytes: number(env, "PA_MAX_PHOTO_BYTES", { low: 0, high: 4 * 1024 * 1024, above: true }),
    maxChatBodyBytes: number(env, "PA_MAX_CHAT_BODY_BYTES", { low: 0, high: 6 * 1024 * 1024, above: true }),
    maxActions: number(env, "PA_MAX_ACTIONS", { low: 0, high: 3, above: true }),
    codeMinutes: number(env, "PA_PAIRING_CODE_MINUTES", { low: 0, high: 60, above: true }),
    codeAttempts: number(env, "PA_PAIRING_CODE_ATTEMPTS", { low: 0, high: 10, above: true }),
    retryPauseMs: env.PA_RETRY_PAUSE_MS === undefined ? 1500 : Number(env.PA_RETRY_PAUSE_MS),
    firebaseProjectId: (env.PA_FIREBASE_PROJECT_ID || "").trim(),
    userPerMinute: number(env, "PA_USER_REQUESTS_PER_MINUTE", { low: 0, above: true }),
    userPerDay: number(env, "PA_USER_REQUESTS_PER_DAY", { low: 0, above: true }),
    totalPerMinute: number(env, "PA_TOTAL_REQUESTS_PER_MINUTE", { low: 0, above: true }),
    totalPerDay: number(env, "PA_TOTAL_REQUESTS_PER_DAY", { low: 0, above: true }),
    newUsersPerDay: number(env, "PA_NEW_USERS_PER_DAY", { low: 0 }),
    devicesPerUser: number(env, "PA_DEVICES_PER_USER", { low: 0, high: 20, above: true }),
  };
  if (s.firebaseProjectId && !/^[a-z0-9-]{4,40}$/.test(s.firebaseProjectId)) throw new ConfigError("PA_FIREBASE_PROJECT_ID");
  if (s.perDay < s.perMinute) throw new ConfigError("PA_REQUESTS_PER_DAY");
  if (s.maxChatBodyBytes < s.maxBodyBytes) throw new ConfigError("PA_MAX_CHAT_BODY_BYTES");
  if (s.maxContextChars < s.maxMessageChars) throw new ConfigError("PA_MAX_CONTEXT_CHARS");
  return s;
}

// ---------------------------------------------------------------- replies and errors

class ApiError extends Error {
  constructor(status, code, message, { retryAfter, headers = {} } = {}) {
    super(message);
    this.status = status;
    this.code = code;
    this.retryAfter = retryAfter;
    this.headers = { ...headers };
    if (retryAfter !== undefined) this.headers["Retry-After"] = String(retryAfter);
  }
}

const unauthorized = (message = "Missing or invalid device token") =>
  new ApiError(401, "unauthorized", message, { headers: { "WWW-Authenticate": "Bearer" } });
const rateLimited = (seconds, message = "Too many requests") =>
  new ApiError(429, "rate_limited", message, { retryAfter: seconds });
const invalid = (message, status = 400) => new ApiError(status, "invalid_request", message);

function json(status, body, headers = {}) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "content-type": "application/json", "cache-control": "no-store", ...headers },
  });
}

function errorResponse(err) {
  const error = { code: err.code, message: err.message };
  if (err.retryAfter !== undefined) error.retry_after = err.retryAfter;
  return json(err.status, { error }, err.headers);
}

// ---------------------------------------------------------------- reading requests

async function readBody(request, limit) {
  const declared = request.headers.get("content-length");
  if (declared !== null && !(/^\d+$/.test(declared) && Number(declared) <= limit)) {
    throw invalid("Request body is too large", 413);
  }
  if (!request.body) return new Uint8Array();
  // Count while reading, so a missing or wrong length header cannot sneak a large body through.
  const reader = request.body.getReader();
  const chunks = [];
  let size = 0;
  for (;;) {
    const { done, value } = await reader.read();
    if (done) break;
    size += value.length;
    if (size > limit) {
      reader.cancel().catch(() => {});
      throw invalid("Request body is too large", 413);
    }
    chunks.push(value);
  }
  const out = new Uint8Array(size);
  let at = 0;
  for (const c of chunks) {
    out.set(c, at);
    at += c.length;
  }
  return out;
}

function parseJson(bytes) {
  try {
    return JSON.parse(new TextDecoder("utf-8", { fatal: true }).decode(bytes));
  } catch {
    throw invalid("Request body is not valid JSON");
  }
}

const isObject = (v) => typeof v === "object" && v !== null && !Array.isArray(v);
const own = (o, k) => Object.prototype.hasOwnProperty.call(o, k);
const chars = (s) => [...s].length;

// Field checks that answer like the laptop server: name the field and the rule, never the value.
function checkFields(body, allowed, where = "") {
  if (!isObject(body)) throw invalid(`Invalid field: ${where || "body"} (Input should be a valid dictionary)`);
  for (const key of Object.keys(body)) {
    if (!allowed.includes(key)) throw invalid(`Unknown field: ${where ? `${where}.` : ""}${key}`);
  }
}

function requireField(body, key, where = "") {
  if (!own(body, key)) throw invalid(`Missing field: ${where ? `${where}.` : ""}${key}`);
  return body[key];
}

function stringField(value, name, { min = 1, max } = {}) {
  if (typeof value !== "string") throw invalid(`Invalid field: ${name} (Input should be a valid string)`);
  const n = chars(value);
  if (n < min) throw invalid(`Invalid field: ${name} (String should have at least ${min} character${min === 1 ? "" : "s"})`);
  if (max !== undefined && n > max) throw invalid(`Invalid field: ${name} (String should have at most ${max} characters)`);
  return value;
}

const UUID = /^(?:urn:uuid:)?\{?[0-9a-f]{8}-?[0-9a-f]{4}-?[0-9a-f]{4}-?[0-9a-f]{4}-?[0-9a-f]{12}\}?$/i;

// ---------------------------------------------------------------- secrets and hashes

const CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";

function randomCode() {
  // Rejection sampling, so every letter is equally likely.
  let code = "";
  while (code.length < 8) {
    const bytes = crypto.getRandomValues(new Uint8Array(16));
    for (const b of bytes) {
      if (b < 248 && code.length < 8) code += CODE_ALPHABET[b % 31];
    }
  }
  return code;
}

function randomToken() {
  const bytes = crypto.getRandomValues(new Uint8Array(32));
  let binary = "";
  for (const b of bytes) binary += String.fromCharCode(b);
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

export async function hashSecret(value) {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value));
  return [...new Uint8Array(digest)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

function sameHash(a, b) {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}

const normaliseCode = (code) => code.toUpperCase().replace(/[- ]/g, "");
const iso = (ms) => new Date(ms).toISOString().replace(/\.\d{3}Z$/, "+00:00");

// ---------------------------------------------------------------- pairing

/** Make a new one-time code; any older unused code stops working. Used by scripts/pairing-code.mjs logic and tests. */
export async function createPairingCode(db, settings, nowMs = Date.now()) {
  const code = randomCode();
  const expires = nowMs + settings.codeMinutes * 60000;
  await db.batch([
    db.prepare("DELETE FROM pairing_codes WHERE used_at IS NULL"),
    db.prepare("INSERT INTO pairing_codes (code_hash, expires_at) VALUES (?, ?)").bind(await hashSecret(code), iso(expires)),
  ]);
  return { code, expiresMs: expires };
}

async function redeemPairingCode(db, settings, code, deviceName, nowMs) {
  const row = await db.prepare("SELECT code_hash, expires_at, attempts FROM pairing_codes WHERE used_at IS NULL").first();
  if (!row) return null;
  if (row.attempts >= settings.codeAttempts || Date.parse(row.expires_at) <= nowMs) return null;
  if (!sameHash(row.code_hash, await hashSecret(normaliseCode(code)))) {
    await db.prepare("UPDATE pairing_codes SET attempts = attempts + 1 WHERE code_hash = ?").bind(row.code_hash).run();
    return null;
  }
  const stamp = iso(nowMs);
  const claimed = await db
    .prepare("UPDATE pairing_codes SET used_at = ? WHERE code_hash = ? AND used_at IS NULL")
    .bind(stamp, row.code_hash)
    .run();
  if (claimed.meta.changes !== 1) return null; // another request used it a moment ago
  const token = randomToken();
  // D-027: one paired device. Pairing a new one signs the old one out.
  await db.batch([
    db.prepare("UPDATE devices SET revoked_at = ? WHERE revoked_at IS NULL AND user_uid IS NULL").bind(stamp),
    db.prepare("INSERT INTO devices (name, token_hash, created_at) VALUES (?, ?, ?)").bind(deviceName, await hashSecret(token), stamp),
  ]);
  return token;
}

async function requireDevice(request, db) {
  const header = request.headers.get("authorization") || "";
  const match = /^(\S+)\s+(.+)$/.exec(header.trim());
  if (!match || match[1].toLowerCase() !== "bearer" || !match[2]) throw unauthorized();
  const device = await db
    .prepare(
      "SELECT d.id, d.name, d.user_uid, u.blocked FROM devices d LEFT JOIN users u ON u.uid = d.user_uid " +
        "WHERE d.token_hash = ? AND d.revoked_at IS NULL",
    )
    .bind(await hashSecret(match[2]))
    .first();
  if (!device || device.blocked) throw unauthorized();
  return device;
}

// ---------------------------------------------------------------- rate limits

const secondsToMidnightUtc = (nowMs) => {
  const d = new Date(nowMs);
  return Math.max(1, Math.ceil((Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), d.getUTCDate() + 1) - nowMs) / 1000));
};

export const EVERYONE_BUSY = "Hayz is busy right now. Try again in a minute.";
export const EVERYONE_DONE = "Hayz has reached today's limit for everyone. Try again tomorrow.";

/**
 * Per phone: a minute window and a daily count (the owner's paired phone has the laptop limits,
 * signed-in people smaller ones). For everyone together: a minute window and a daily count, kept
 * under Gemini's free limits (D-066). A refused request uses up nothing.
 */
async function limitDevice(db, device, settings, nowMs) {
  const signedIn = device.user_uid !== null && device.user_uid !== undefined;
  const perMinute = signedIn ? settings.userPerMinute : settings.perMinute;
  const perDay = signedIn ? settings.userPerDay : settings.perDay;

  // Minute windows live in the database because a Worker can run in several places at once.
  await db.prepare("DELETE FROM minute_hits WHERE at_ms <= ?").bind(nowMs - 60000).run();
  const mine = await db
    .prepare("SELECT COUNT(*) AS n, MIN(at_ms) AS oldest FROM minute_hits WHERE device_id = ? AND at_ms > ?")
    .bind(device.id, nowMs - 60000)
    .first();
  if (mine.n >= perMinute) throw rateLimited(Math.max(1, Math.ceil((mine.oldest + 60000 - nowMs) / 1000)));
  const all = await db
    .prepare("SELECT COUNT(*) AS n, MIN(at_ms) AS oldest FROM minute_hits WHERE at_ms > ?")
    .bind(nowMs - 60000)
    .first();
  if (all.n >= settings.totalPerMinute) {
    throw rateLimited(Math.max(1, Math.ceil((all.oldest + 60000 - nowMs) / 1000)), EVERYONE_BUSY);
  }
  const hit = await db.prepare("INSERT INTO minute_hits (device_id, at_ms) VALUES (?, ?)").bind(device.id, nowMs).run();
  const undoHit = () => db.prepare("DELETE FROM minute_hits WHERE rowid = ?").bind(hit.meta.last_row_id).run();

  // Per day, counted in UTC.
  const day = new Date(nowMs).toISOString().slice(0, 10);
  const [, updated] = await db.batch([
    db.prepare("INSERT INTO usage (device_id, day, count) VALUES (?, ?, 0) ON CONFLICT(device_id, day) DO NOTHING").bind(device.id, day),
    db.prepare("UPDATE usage SET count = count + 1 WHERE device_id = ? AND day = ? AND count < ?").bind(device.id, day, perDay),
  ]);
  if (updated.meta.changes !== 1) {
    await undoHit();
    throw rateLimited(secondsToMidnightUtc(nowMs));
  }
  const [, total] = await db.batch([
    db.prepare("INSERT INTO total_usage (day, count) VALUES (?, 0) ON CONFLICT(day) DO NOTHING").bind(day),
    db.prepare("UPDATE total_usage SET count = count + 1 WHERE day = ? AND count < ?").bind(day, settings.totalPerDay),
  ]);
  if (total.meta.changes !== 1) {
    await db.batch([
      db.prepare("UPDATE usage SET count = count - 1 WHERE device_id = ? AND day = ?").bind(device.id, day),
      db.prepare("DELETE FROM minute_hits WHERE rowid = ?").bind(hit.meta.last_row_id),
    ]);
    throw rateLimited(secondsToMidnightUtc(nowMs), EVERYONE_DONE);
  }
}

// ---------------------------------------------------------------- signing in (D-066)

async function signIn(request, env, settings, deps) {
  const body = parseJson(await readBody(request, settings.maxBodyBytes));
  checkFields(body, ["id_token", "device_name"]);
  const idToken = stringField(requireField(body, "id_token"), "id_token", { max: 4096 });
  const deviceName = own(body, "device_name") ? stringField(body.device_name, "device_name", { max: 50 }) : "Phone";
  if (!settings.firebaseProjectId) {
    throw new ApiError(503, "provider_unavailable", "Sign-in isn't set up on the server yet.");
  }
  let person;
  try {
    person = await verifyFirebaseToken(idToken, settings.firebaseProjectId, { fetchImpl: deps.fetch, nowMs: deps.now() });
  } catch (err) {
    if (err instanceof TokenError) throw unauthorized("Sign-in didn't work. Please sign in again.");
    console.error(`sign-in keys unavailable: ${err && err.name}`);
    throw new ApiError(503, "provider_unavailable", "Sign-in is not available right now. Try again soon.");
  }

  const db = env.DB;
  const nowMs = deps.now();
  const stamp = iso(nowMs);
  const day = stamp.slice(0, 10);
  const known = await db.prepare("SELECT uid, blocked FROM users WHERE uid = ?").bind(person.uid).first();
  if (known && known.blocked) throw unauthorized("This account can't use Hayz.");
  if (!known) {
    // A cap on new accounts a day, so a stranger with the app can't make many to get round the limits.
    const fresh = await db.prepare("SELECT COUNT(*) AS n FROM users WHERE substr(created_at, 1, 10) = ?").bind(day).first();
    if (fresh.n >= settings.newUsersPerDay) {
      throw rateLimited(secondsToMidnightUtc(nowMs), "Hayz isn't taking new sign-ups today. Try again tomorrow.");
    }
  }
  const token = randomToken();
  await db.batch([
    db
      .prepare(
        "INSERT INTO users (uid, email, provider, created_at, last_seen_at) VALUES (?, ?, ?, ?, ?) " +
          "ON CONFLICT(uid) DO UPDATE SET email = excluded.email, provider = excluded.provider, last_seen_at = excluded.last_seen_at",
      )
      .bind(person.uid, person.email, person.provider, stamp, stamp),
    db
      .prepare("INSERT INTO devices (name, token_hash, created_at, user_uid) VALUES (?, ?, ?, ?)")
      .bind(deviceName.trim() || "Phone", await hashSecret(token), stamp, person.uid),
    // Each person keeps their newest few phones; older ones are signed out.
    db
      .prepare(
        "UPDATE devices SET revoked_at = ? WHERE user_uid = ? AND revoked_at IS NULL AND id NOT IN " +
          "(SELECT id FROM devices WHERE user_uid = ? AND revoked_at IS NULL ORDER BY id DESC LIMIT ?)",
      )
      .bind(stamp, person.uid, person.uid, settings.devicesPerUser),
  ]);
  console.log(`sign-in provider=${person.provider} new=${known ? "no" : "yes"}`);
  return json(200, { token });
}

// ---------------------------------------------------------------- chat

const MAX_MESSAGES_IN_REQUEST = 100;
const NOTHING_USABLE = "I couldn't turn that into an action. Please say it again with the day and time.";
const STATUS = { provider_unavailable: 503, provider_quota: 503, provider_blocked: 422 };
const PHOTO_TYPES = ["image/jpeg", "image/png", "image/webp"];

function checkChatBody(body) {
  checkFields(body, ["messages", "client_time", "request_id", "image"]);
  const messages = requireField(body, "messages");
  if (!Array.isArray(messages)) throw invalid("Invalid field: messages (Input should be a valid list)");
  if (messages.length < 1) throw invalid("Invalid field: messages (List should have at least 1 item after validation, not 0)");
  if (messages.length > MAX_MESSAGES_IN_REQUEST) {
    throw invalid(`Invalid field: messages (List should have at most ${MAX_MESSAGES_IN_REQUEST} items after validation, not ${messages.length})`);
  }
  messages.forEach((m, i) => {
    const where = `messages.${i}`;
    checkFields(m, ["role", "text"], where);
    const role = requireField(m, "role", where);
    if (role !== "user" && role !== "assistant") throw invalid(`Invalid field: ${where}.role (Input should be 'user' or 'assistant')`);
    stringField(requireField(m, "text", where), `${where}.text`);
  });
  const clientTime = parseAwareTime(requireField(body, "client_time"));
  if (!clientTime) throw invalid("Invalid field: client_time (Input should be a valid datetime with a UTC offset)");
  const requestId = requireField(body, "request_id");
  if (typeof requestId !== "string" || !UUID.test(requestId)) throw invalid("Invalid field: request_id (Input should be a valid UUID)");
  let image = null;
  if (own(body, "image") && body.image !== null) {
    checkFields(body.image, ["mime_type", "data"], "image");
    const mime = requireField(body.image, "mime_type", "image");
    if (!PHOTO_TYPES.includes(mime)) throw invalid("Invalid field: image.mime_type (Input should be 'image/jpeg', 'image/png' or 'image/webp')");
    stringField(requireField(body.image, "data", "image"), "image.data", { min: 4 });
    image = body.image;
  }
  if (messages[messages.length - 1].role !== "user") {
    throw invalid("Invalid field: body (Value error, the last message must be from the user)");
  }
  return { messages, clientTime, requestId, image };
}

function decodePhoto(image, maxBytes) {
  const data = image.data;
  if (data.length % 4 !== 0 || !/^[A-Za-z0-9+/]*={0,2}$/.test(data)) throw invalid("The photo is not valid base64");
  let bytes;
  try {
    const binary = atob(data);
    bytes = new Uint8Array(binary.length);
    for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
  } catch {
    throw invalid("The photo is not valid base64");
  }
  if (bytes.length > maxBytes) throw invalid(`The photo is larger than ${maxBytes} bytes`);
  const starts = (sig) => sig.every((b, i) => bytes[i] === b);
  const ascii = (from, s) => [...s].every((c, i) => bytes[from + i] === c.charCodeAt(0));
  const ok =
    (image.mime_type === "image/jpeg" && starts([0xff, 0xd8, 0xff])) ||
    (image.mime_type === "image/png" && starts([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a])) ||
    (image.mime_type === "image/webp" && ascii(0, "RIFF") && ascii(8, "WEBP"));
  if (!ok) throw invalid("The photo is not the kind it says it is");
  return { mimeType: image.mime_type, bytes };
}

export function trimContext(messages, maxMessages, maxChars) {
  const kept = [];
  let total = 0;
  for (let i = messages.length - 1; i >= 0; i--) {
    const m = messages[i];
    const n = chars(m.text);
    if (kept.length >= maxMessages || (kept.length && total + n > maxChars)) break;
    kept.push({ role: m.role, text: m.text });
    total += n;
  }
  return kept.reverse();
}

async function chat(request, env, settings, deps) {
  const bytes = await readBody(request, settings.maxChatBodyBytes);
  const body = parseJson(bytes);
  const device = await requireDevice(request, env.DB);
  await limitDevice(env.DB, device, settings, deps.now());
  const req = checkChatBody(body);

  const tooLong = req.messages.findIndex((m) => chars(m.text) > settings.maxMessageChars);
  if (tooLong !== -1) throw invalid(`Message ${tooLong} is longer than ${settings.maxMessageChars} characters`);
  const photo = req.image ? decodePhoto(req.image, settings.maxPhotoBytes) : null;

  const started = Date.now();
  const messages = trimContext(req.messages, settings.maxContextMessages, settings.maxContextChars);
  if (photo) messages[messages.length - 1].photo = photo;
  const clientTime = formatIso(req.clientTime);
  const context = { clientTime, instructions: buildInstructions(clientTime) };

  let provider;
  let result;
  try {
    provider = deps.provider || buildProvider(settings, deps.fetch);
    result = await generateWithRetry(provider, messages, TOOL_DEFINITIONS, context, settings);
  } catch (err) {
    if (!(err instanceof ProviderError)) throw err;
    console.log(`chat ${req.requestId} device=${device.id} outcome=${err.code}`);
    throw new ApiError(STATUS[err.code] || 503, err.code, err.userMessage);
  }

  const checked = checkActions(result.toolCalls, req.clientTime, settings.maxActions);
  console.log(
    `chat ${req.requestId} device=${device.id} outcome=ok provider=${result.provider} sent=${messages.length} ` +
      `photo=${photo ? "yes" : "no"} actions=${checked.actions.length} ` +
      `dropped=${checked.rejected.map((r) => r.reason).join(",") || "-"} ms=${Date.now() - started}`,
  );
  return json(200, {
    reply: result.text || (checked.actions.length ? "" : NOTHING_USABLE),
    actions: checked.actions,
    provider: result.provider,
  });
}

// ---------------------------------------------------------------- routes

async function route(request, env, deps) {
  const url = new URL(request.url);
  const routes = {
    "/v1/health": "GET",
    "/v1/pair": "POST",
    "/v1/unpair": "POST",
    "/v1/chat": "POST",
    "/v1/auth/firebase": "POST",
  };
  const method = routes[url.pathname];
  if (!method) {
    // Unknown address: still read the body within the normal limit, then say not found.
    throw invalid("Not found", 404);
  }
  if (request.method !== method) throw invalid("Method not allowed", 405);

  let settings;
  try {
    settings = loadSettings(env);
  } catch (err) {
    if (err instanceof ConfigError) {
      console.error(`settings are invalid: ${err.message}`);
      throw new ApiError(500, "internal", "Something went wrong");
    }
    throw err;
  }

  if (url.pathname === "/v1/health") return json(200, { status: "ok" });

  if (url.pathname === "/v1/chat") return chat(request, env, settings, deps);

  if (url.pathname === "/v1/auth/firebase") return signIn(request, env, settings, deps);

  const bytes = await readBody(request, settings.maxBodyBytes);

  if (url.pathname === "/v1/pair") {
    const body = parseJson(bytes);
    checkFields(body, ["code", "device_name"]);
    const code = stringField(requireField(body, "code"), "code", { max: 20 });
    const deviceName = own(body, "device_name") ? stringField(body.device_name, "device_name", { max: 50 }) : "Phone";
    const token = await redeemPairingCode(env.DB, settings, code, deviceName.trim() || "Phone", deps.now());
    if (!token) throw unauthorized("Pairing code is wrong or expired. Make a new one on the laptop.");
    return json(200, { token });
  }

  // /v1/unpair: revoke the token used for this request.
  const device = await requireDevice(request, env.DB);
  await env.DB.prepare("UPDATE devices SET revoked_at = ? WHERE id = ? AND revoked_at IS NULL")
    .bind(iso(deps.now()), device.id)
    .run();
  return json(200, { status: "unpaired" });
}

export async function handle(request, env, deps = {}) {
  const fullDeps = { now: () => Date.now(), fetch: (...a) => fetch(...a), ...deps };
  try {
    return await route(request, env, fullDeps);
  } catch (err) {
    if (err instanceof ApiError) return errorResponse(err);
    // Last line of defence: only the error type and path are logged, never request data.
    console.error(`internal error ${err && err.name} on ${request.method} ${new URL(request.url).pathname}`);
    return errorResponse(new ApiError(500, "internal", "Something went wrong"));
  }
}

export default {
  fetch(request, env) {
    return handle(request, env);
  },
};
