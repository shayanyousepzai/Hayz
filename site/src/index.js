// The Hayz download page (D-067). Serves the page from ./public and hands out the Android app.
// The app file is bigger than one Cloudflare file may be (25 MiB), so the deploy splits it into
// parts (public/apk/part-0, part-1, ...) with public/apk/manifest.json, and this joins them again.

const APK_TYPE = "application/vnd.android.package-archive";

async function manifest(env, url) {
  const r = await env.ASSETS.fetch(new URL("/apk/manifest.json", url));
  if (!r.ok) return null;
  const m = await r.json();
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
            if (!r.ok || !r.body) throw new Error(`missing ${part}`);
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
