// The Hayz download page (D-067), run by Cloudflare Pages in front of the files in this folder.
// Serves the page and hands out the apps: the Android app at /download/hayz.apk and the iPhone
// install file at /download/hayz.ipa (D-068). Each file can be bigger than one Cloudflare file may be
// (25 MiB), so the deploy splits it into parts (apk/part-00, ... and ipa/part-00, ...) with a
// manifest.json beside them, and this joins them again.

const KINDS = {
  apk: { type: "application/vnd.android.package-archive", name: "hayz.apk" },
  ipa: { type: "application/octet-stream", name: "Hayz.ipa" },
};

async function manifest(env, url, kind) {
  const r = await env.ASSETS.fetch(new URL(`/${kind}/manifest.json`, url));
  if (!r.ok || !(r.headers.get("content-type") || "").includes("json")) return null;
  let m;
  try { m = await r.json(); } catch { return null; }
  const ok = m && typeof m.version === "string" && Number.isInteger(m.size) && m.size > 0 &&
    Array.isArray(m.parts) && m.parts.length > 0 && m.parts.every((p) => /^part-\d{1,2}$/.test(p));
  return ok ? m : null;
}

function notReady() {
  return Response.json({ error: "The app file isn't ready yet. Try again later." },
    { status: 503, headers: { "cache-control": "no-store", "retry-after": "600" } });
}

function about(m) {
  return m ? { version: m.version, size: m.size, sha256: m.sha256 } : null;
}

async function serve(request, env, ctx, url, kind) {
  if (request.method !== "GET" && request.method !== "HEAD") return new Response("Method not allowed", { status: 405 });
  const m = await manifest(env, url, kind);
  if (!m) return notReady();
  const headers = {
    "content-type": KINDS[kind].type,
    "content-length": String(m.size),
    "content-disposition": `attachment; filename="${KINDS[kind].name}"`,
    "cache-control": "no-store",
    "x-content-type-options": "nosniff",
  };
  if (request.method === "HEAD") return new Response(null, { headers });
  const { readable, writable } = new FixedLengthStream(m.size);
  ctx.waitUntil((async () => {
    try {
      for (const part of m.parts) {
        const r = await env.ASSETS.fetch(new URL(`/${kind}/${part}`, url));
        if (!r.ok || !r.body || (r.headers.get("content-type") || "").startsWith("text/html")) throw new Error(`missing ${kind}/${part}`);
        await r.body.pipeTo(writable, { preventClose: true });
      }
      await writable.close();
    } catch (e) {
      console.error(`${kind} stream failed: ${e && e.message}`);
      await writable.abort(e);
    }
  })());
  return new Response(readable, { headers });
}

export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    const path = url.pathname;

    if (path.startsWith("/apk/") || path.startsWith("/ipa/")) return new Response("Not found", { status: 404 });

    // The Android fields stay at the top level so older copies of the page keep working.
    if (path === "/download/info") {
      const [apk, ipa] = await Promise.all([manifest(env, url, "apk"), manifest(env, url, "ipa")]);
      if (!apk && !ipa) return notReady();
      return Response.json({ ...(about(apk) || {}), android: about(apk), iphone: about(ipa) },
        { headers: { "cache-control": "no-store" } });
    }

    if (path === "/download/hayz.apk" || path === "/download") return serve(request, env, ctx, url, "apk");
    if (path === "/download/hayz.ipa" || path === "/download/Hayz.ipa") return serve(request, env, ctx, url, "ipa");

    return env.ASSETS.fetch(request);
  },
};
