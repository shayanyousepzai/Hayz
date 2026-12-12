// The hero's line field: rows of light receding into the distance, rising at the sides like the
// reference, with the Hayz "Ear wave" (a voice line that lifts into two cat ears) moving through the
// middle of every row like someone speaking. Also fills in the download button's version and size.
(() => {
  const canvas = document.getElementById("field");
  const ctx = canvas.getContext("2d");
  const still = matchMedia("(prefers-reduced-motion: reduce)");
  const ROWS = 64, NEAR = 1, FAR = 16, STEPS = 180;
  let w = 0, h = 0, dpr = 1, frame = 0, visible = true;

  // The Ear wave shape, from the app's logo path, as a height for x in -1..1 (0 at the edges).
  const mark = [[-1, 0], [-0.44, 0], [-0.28, 1], [-0.08, 0.44], [0, 0.36], [0.08, 0.44], [0.28, 1], [0.44, 0], [1, 0]];
  function ear(x) {
    if (x <= -1 || x >= 1) return 0;
    for (let i = 1; i < mark.length; i++) {
      const [x1, y1] = mark[i], [x0, y0] = mark[i - 1];
      if (x <= x1) { const t = (x - x0) / (x1 - x0); const s = t * t * (3 - 2 * t); return y0 + (y1 - y0) * s; }
    }
    return 0;
  }

  function size() {
    dpr = Math.min(devicePixelRatio || 1, 2);
    w = canvas.clientWidth; h = canvas.clientHeight;
    canvas.width = Math.round(w * dpr); canvas.height = Math.round(h * dpr);
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  }

  function draw(time) {
    const t = time / 1000;
    ctx.clearRect(0, 0, w, h);
    const horizon = h * 0.62, f = Math.min(w, 1400) * 0.55, cx = w / 2;
    const camera = 1.15; // how high we look from
    const voice = still.matches ? 0.8 : 0.55 + 0.35 * Math.sin(t * 1.3) * Math.sin(t * 0.47 + 1);
    for (let r = ROWS - 1; r >= 0; r--) {
      const z = NEAR + (FAR - NEAR) * (r / (ROWS - 1)) ** 1.5;
      const near = 1 - r / (ROWS - 1);
      ctx.beginPath();
      for (let i = 0; i <= STEPS; i++) {
        const u = i / STEPS * 2 - 1;          // -1..1 across the row
        const x = u * 9;                       // world units across
        const valley = Math.pow(Math.abs(u), 2.4) * 5.2;   // the sides rise like the reference
        const swell = 0.18 * Math.sin(u * 3 + z * 0.6 - t * 0.5);
        const wave = ear(x / 2.6) * 1.1 * voice * (0.35 + 0.65 * Math.sin(z * 0.9 - t * 2.2) ** 2);
        const y = valley + swell + wave;
        const sx = cx + (x * f) / z;
        const sy = horizon + ((camera - y) * f) / z * 0.55;
        i ? ctx.lineTo(sx, sy) : ctx.moveTo(sx, sy);
      }
      const a = 0.05 + 0.5 * near ** 1.6;
      const g = ctx.createLinearGradient(0, 0, w, 0);
      g.addColorStop(0, `rgba(126,145,134,${a * 0.5})`);
      g.addColorStop(0.5, `rgba(241,244,242,${a})`);
      g.addColorStop(1, `rgba(126,145,134,${a * 0.5})`);
      ctx.strokeStyle = g;
      ctx.lineWidth = 0.6 + near * 0.9;
      ctx.stroke();
    }
    // fade the field into the page at the top and bottom
    const fade = ctx.createLinearGradient(0, 0, 0, h);
    fade.addColorStop(0, "rgba(13,15,14,1)");
    fade.addColorStop(0.42, "rgba(13,15,14,0.75)");
    fade.addColorStop(0.62, "rgba(13,15,14,0)");
    fade.addColorStop(0.92, "rgba(13,15,14,0)");
    fade.addColorStop(1, "rgba(13,15,14,1)");
    ctx.fillStyle = fade;
    ctx.fillRect(0, 0, w, h);
  }

  function loop(time) {
    draw(time);
    if (!still.matches && visible) frame = requestAnimationFrame(loop);
  }
  function start() { cancelAnimationFrame(frame); size(); if (still.matches) draw(0); else frame = requestAnimationFrame(loop); }

  addEventListener("resize", start);
  still.addEventListener?.("change", start);
  new IntersectionObserver(([e]) => { visible = e.isIntersecting; if (visible) start(); else cancelAnimationFrame(frame); }).observe(canvas);
  start();

  // Which phone is this? iPadOS reports itself as a Mac, so a touch screen on "Macintosh" counts too.
  const ua = navigator.userAgent;
  const onIphone = /iPhone|iPad|iPod/.test(ua) || (/Macintosh/.test(ua) && navigator.maxTouchPoints > 1);

  // The Install section shows one phone at a time; the switch picks which.
  const tabs = { android: document.getElementById("tab-android"), iphone: document.getElementById("tab-iphone") };
  function show(os) {
    for (const [name, tab] of Object.entries(tabs)) {
      const on = name === os;
      tab.setAttribute("aria-selected", String(on));
      tab.tabIndex = on ? 0 : -1;
      document.getElementById(tab.getAttribute("aria-controls")).hidden = !on;
    }
  }
  for (const [name, tab] of Object.entries(tabs)) {
    tab.addEventListener("click", () => show(name));
    tab.addEventListener("keydown", (e) => {
      if (e.key !== "ArrowLeft" && e.key !== "ArrowRight") return;
      const other = name === "android" ? "iphone" : "android";
      show(other); tabs[other].focus(); e.preventDefault();
    });
  }
  show(onIphone ? "iphone" : "android");
  document.getElementById("get-ios").addEventListener("click", () => show("iphone"));

  // On an iPhone, the iPhone button comes first and stands out.
  const get = document.getElementById("get"), label = document.getElementById("get-label"), file = document.getElementById("file");
  const ios = document.getElementById("get-ios"), ipaLink = document.getElementById("get-ipa"), ipaNote = document.getElementById("ipa-file");
  if (onIphone) {
    get.classList.add("ghost"); ios.classList.remove("ghost");
    ios.parentNode.insertBefore(ios, get);
  }

  // Version and size of each app file, or a calm "not ready" state if one hasn't been published yet.
  const mb = (n) => Math.round(n / 1048576);
  fetch("/download/info", { cache: "no-store" })
    .then((r) => (r.ok ? r.json() : Promise.reject(r.status)))
    .then((info) => {
      const android = info.android || (info.version ? info : null), iphone = info.iphone;
      if (!android) closeAndroid();
      if (!iphone) closeIphone();
      file.textContent = onIphone
        ? (iphone ? `iPhone version ${iphone.version}, ${mb(iphone.size)} MB, installed from a computer` : "The iPhone file is being prepared. Check back shortly.")
        : (android ? `Version ${android.version}, ${mb(android.size)} MB, for Android 14 or newer` : "The Android app is being prepared. Check back shortly.");
      if (iphone) ipaNote.textContent = `Hayz.ipa is ${mb(iphone.size)} MB. With a free Apple ID the app opens for 7 days, then you install it again the same way. Needs iOS 17 or newer.`;
    })
    .catch(() => {
      closeAndroid(); closeIphone();
      file.textContent = "The app files are being prepared. Check back shortly.";
    });

  function closeAndroid() {
    get.setAttribute("aria-disabled", "true");
    get.removeAttribute("href");
    label.textContent = "Android download opens soon";
  }
  function closeIphone() {
    ipaLink.removeAttribute("href");
    ipaLink.removeAttribute("download");
    ipaLink.textContent = "Hayz.ipa (ready soon)";
    ipaNote.textContent = "The iPhone file is being prepared. Check back shortly.";
  }
})();
