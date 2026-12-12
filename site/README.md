# Hayz download page

The page people visit to get Hayz for Android: https://hayzai.pages.dev (D-067).

- `public/` is the page: `index.html`, `styles.css`, `field.js` (the 3D line landscape at the top) and the icon.
  It runs on Cloudflare Pages, project `hayzai`.
  Colours and type follow the app's Mist look (`branding/screen-designs/DESIGN-LOOK.md`).
- `public/_worker.js` is the small script that serves the page and the app file. A Cloudflare file may be
  at most 25 MiB and the app is bigger, so the deploy splits it into parts and the Worker joins them again at
  `/download/hayz.apk`. `/download/info` gives the version and size the page shows.
- `.github/workflows/site.yml` builds the app and deploys everything whenever the app or the page changes on main.

## One-time setup (the owner does this)

1. In Cloudflare, open **My Profile**, then **API Tokens**, then **Create Token**, then **Create Custom Token**.
   Give it the permission **Account**, **Cloudflare Pages**, **Edit**, and limit it to the account that holds Hayz.
2. In GitHub, open the repository's **Settings**, then **Secrets and variables**, then **Actions**, and add a
   secret named `CLOUDFLARE_API_TOKEN` holding that token.
3. Run **Download page** from the **Actions** tab, or merge to main.

The token is never written into the code or the chat.

## Try it on a computer

Open `public/index.html` through any local web server (for example `python3 -m http.server` in `public/`).
Without the app file the button reads "Download opens soon".
