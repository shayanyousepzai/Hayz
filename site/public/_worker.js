// The Hayz download page (D-067), run by Cloudflare Pages in front of the files in this folder.
// Serves the page and hands out the Android app. The app file is bigger than one Cloudflare file may
// be (25 MiB), so the deploy splits it into parts (apk/part-00, part-01, ...) with apk/manifest.json,
// and this joins them again at /download/hayz.apk.

const APK_TYPE = "application/vnd.android.package-archive";

async function manifest(env, url) {
  const r = await env.ASSETS.fetch(new URL("/apk/manifest.json", url));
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

export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);

    if (url.pathname.startsWith("/apk/")) return new Response("Not found", { status: 404 });

    if (url.pathname === "/download/info") {
      const m = await manifest(env, url);
      if (!m) return notReady();
      return Response.json({ version: m.version, size: m.size, sha256: m.sha256 },
        { headers: { "cache-control": "no-store" } });
    }

    if (url.pathname === "/download/hayz.apk" || url.pathname === "/download") {
      if (request.method !== "GET" && request.method !== "HEAD") return new Response("Method not allowed", { status: 405 });
      const m = await manifest(env, url);
      if (!m) return notReady();
      const headers = {
        "content-type": APK_TYPE,
        "content-length": String(m.size),
        "content-disposition": 'attachment; filename="hayz.apk"',
        "cache-control": "no-store",
        "x-content-type-options": "nosniff",
      };
      if (request.method === "HEAD") return new Response(null, { headers });
      const { readable, writable } = new FixedLengthStream(m.size);
      ctx.waitUntil((async () => {
        try {
          for (const part of m.parts) {
            const r = await env.ASSETS.fetch(new URL(`/apk/${part}`, url));
            if (!r.ok || !r.body || (r.headers.get("content-type") || "").startsWith("text/html")) throw new Error(`missing ${part}`);
            await r.body.pipeTo(writable, { preventClose: true });
          }
          await writable.close();
        } catch (e) {
          console.error(`apk stream failed: ${e && e.message}`);
          await writable.abort(e);
        }
      })());
      return new Response(readable, { headers });
    }

    return env.ASSETS.fetch(request);
  },
};
