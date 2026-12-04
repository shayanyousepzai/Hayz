# Hayz for iPhone

The iPhone version of the Android app in [`../android`](../android). It talks to the same server
([`../backend`](../backend)) and copies the Android screens and the glass look (D-048 to D-055).

**State:** it builds, and its logic is tested on a Mac against the server with the practice AI.
**It has not been tried on an iPhone yet.**

## Put it on your iPhone

You need the MacBook, a cable, [Impactor](https://github.com/claration/impactor) and your own Apple ID.

1. Make the install file (skip this if you already have `Hayz.ipa`). In Terminal, in this folder:

   ```bash
   ./build.sh
   ```

   The file is `build/Hayz.ipa`.
2. Plug the iPhone into the MacBook, unlock it, and tap **Trust** if it asks.
3. Open **Impactor** and add your Apple ID. Type the password and the code yourself.
4. Drag `Hayz.ipa` into Impactor and install it on your iPhone.
5. If the iPhone says the developer is not trusted: **Settings → General → VPN & Device Management**,
   tap your Apple ID, then **Trust**.
6. Open **Hayz**.

With a free Apple ID the app stops opening after **7 days**; install it again the same way. A free
account also allows only a few apps installed like this at once.

## Chat does not work on the iPhone yet

The server runs on your computer and answers only that computer (`127.0.0.1`). The Android phone
reaches it through a cable. An iPhone has no such link, and `127.0.0.1` on an iPhone means the iPhone
itself. The app accepts only a secure (`https`) address, the same rule as Android.

Two ways forward, both the owner's decision:

| Way | What it means |
|-----|---------------|
| Put the server online with `https` (already planned before release, D-041) | Nothing to change in the app: type the address under **Profile → Connection → Advanced** |
| Share the server on home Wi-Fi without encryption, for testing | Loosens a safety rule. The app would need a change, and others on that Wi-Fi could read your messages and key |

Notes, saved chats and the screens work without a server.

## How the iPhone app differs from Android

An iPhone allows less than Android does.

| Thing | On iPhone |
|-------|-----------|
| Wake phrase, replacing Siri | Not possible, so not built. Tap the microphone |
| Timers and alarms | Not built yet. The card says so |
| Calls | After your yes, the iPhone may ask you to tap **Call** |
| Text messages | After your yes, the message opens ready and you tap **Send** (an iPhone never lets an app send it alone, unlike D-016) |
| Opening apps | Only a fixed list (YouTube, Spotify, WhatsApp, Instagram, Maps and a few more) |
| WhatsApp | The contact's number must start with its country code, such as `+91` |
| Calendar events | Open ready in the iPhone's calendar sheet; you tap **Add** |
| Speaking | Hayz stops listening after a short pause. Urdu listening is probably not offered by Apple; the app then says so |
| Bottom bar | Floating glass bar with icons only, a sliding pill, and the cat for Profile, made to match the owner's reference picture (2026-11-29). Android keeps the labelled bar with the round orb. On iOS 26 and newer it is Apple's liquid glass |
| Going back | The back button, or swipe from the left edge |
| Turning the phone | Upright only |

## For whoever builds it

| Folder or file | What it holds |
|----------------|---------------|
| `Hayz/Core` | The app's rules, plain Swift, tested on a Mac. Mirrors the Kotlin files named at the top of each |
| `Hayz/App` | The screens |
| `Hayz/Phone` | Keychain, microphone and speech, contacts and phone actions |
| `Resources` | Copies of the cat pictures and fonts from `android/`, with the font licences |
| `test.sh` | Tests the rules, then talks to a temporary copy of the server with the practice AI |
| `build.sh` | Compiles for the Simulator as a check and makes `build/Hayz.ipa` |
| `preview.sh` | Runs the app on the Mac (Mac Catalyst) and saves a picture of each screen in `build/screens` |

Run them in this order: `./test.sh`, `./preview.sh`, `./build.sh` (`build.sh` empties `build/`).

There is no Xcode project: the scripts call the Swift compiler directly, so Xcode's large iOS download
is not needed. Needs Xcode 26 and, for the server tests, [uv](https://docs.astral.sh/uv/). The app needs
iOS 17 or newer. Change a rule in `android/` and the same rule here needs changing too.
