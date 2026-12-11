// Checks a Firebase Authentication ID token: the proof, from the phone, that someone signed in with
// Google or with their email. Firebase signs each token with one of Google's rotating keys.
// Rules: https://firebase.google.com/docs/auth/admin/verify-id-tokens (checked 2026-12-11).

export const FIREBASE_KEYS_URL =
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";

const SKEW_SECONDS = 300; // phones' clocks drift a little
let cachedKeys = null; // { keys: Map(kid -> CryptoKey), until: ms }

export class TokenError extends Error {}

function base64UrlBytes(part) {
  if (!/^[A-Za-z0-9_-]*$/.test(part)) throw new TokenError("not base64url");
  const b64 = part.replace(/-/g, "+").replace(/_/g, "/") + "===".slice((part.length + 3) % 4);
  const binary = atob(b64);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
  return bytes;
}

function jsonPart(part) {
  try {
    return JSON.parse(new TextDecoder("utf-8", { fatal: true }).decode(base64UrlBytes(part)));
  } catch {
    throw new TokenError("unreadable part");
  }
}

async function signingKeys(fetchImpl, nowMs) {
  if (cachedKeys && cachedKeys.until > nowMs) return cachedKeys.keys;
  const response = await fetchImpl(FIREBASE_KEYS_URL);
  if (!response.ok) throw new Error(`keys HTTP ${response.status}`);
  const body = await response.json();
  const keys = new Map();
  for (const jwk of Array.isArray(body.keys) ? body.keys : []) {
    if (jwk.kty !== "RSA" || typeof jwk.kid !== "string") continue;
    const key = await crypto.subtle.importKey(
      "jwk",
      { kty: "RSA", n: jwk.n, e: jwk.e, alg: "RS256", ext: true },
      { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
      false,
      ["verify"],
    );
    keys.set(jwk.kid, key);
  }
  const maxAge = /max-age=(\d+)/.exec(response.headers.get("cache-control") || "");
  const seconds = Math.min(maxAge ? Number(maxAge[1]) : 3600, 6 * 3600);
  cachedKeys = { keys, until: nowMs + seconds * 1000 };
  return keys;
}

export function forgetFirebaseKeys() {
  cachedKeys = null;
}

/**
 * Returns { uid, email, provider } for a good token, or throws TokenError.
 * An email account counts only once its address is verified; Google accounts always are.
 */
export async function verifyFirebaseToken(token, projectId, { fetchImpl = fetch, nowMs = Date.now() } = {}) {
  if (typeof token !== "string" || token.length > 4096) throw new TokenError("bad shape");
  const parts = token.split(".");
  if (parts.length !== 3) throw new TokenError("bad shape");
  const header = jsonPart(parts[0]);
  const claims = jsonPart(parts[1]);
  if (header.alg !== "RS256" || typeof header.kid !== "string") throw new TokenError("bad header");

  let keys = await signingKeys(fetchImpl, nowMs);
  if (!keys.has(header.kid)) {
    // Google may have just rotated its keys.
    cachedKeys = null;
    keys = await signingKeys(fetchImpl, nowMs);
  }
  const key = keys.get(header.kid);
  if (!key) throw new TokenError("unknown key");
  const signed = new TextEncoder().encode(`${parts[0]}.${parts[1]}`);
  const ok = await crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, base64UrlBytes(parts[2]), signed);
  if (!ok) throw new TokenError("bad signature");

  const now = Math.floor(nowMs / 1000);
  const firebase = typeof claims.firebase === "object" && claims.firebase !== null ? claims.firebase : {};
  if (claims.iss !== `https://securetoken.google.com/${projectId}`) throw new TokenError("wrong issuer");
  if (claims.aud !== projectId) throw new TokenError("wrong audience");
  if (typeof claims.exp !== "number" || claims.exp <= now) throw new TokenError("expired");
  if (typeof claims.iat !== "number" || claims.iat > now + SKEW_SECONDS) throw new TokenError("from the future");
  if (typeof claims.auth_time !== "number" || claims.auth_time > now + SKEW_SECONDS) throw new TokenError("bad auth time");
  if (typeof claims.sub !== "string" || !claims.sub || claims.sub.length > 128) throw new TokenError("no user");
  const provider = typeof firebase.sign_in_provider === "string" ? firebase.sign_in_provider : "";
  if (!["google.com", "password"].includes(provider)) throw new TokenError("provider not allowed");
  const email = typeof claims.email === "string" ? claims.email.slice(0, 254) : null;
  if (provider === "password" && claims.email_verified !== true) throw new TokenError("email not verified");
  return { uid: claims.sub, email, provider };
}
