# Hayz for iPhone

The iPhone version of the Android app in [`../android`](../android). It talks to the same server
([`../backend`](../backend)) and copies the Android screens and the glass look (D-048 to D-055).

**State:** it has the same features as the Android app as of 11 December 2026, where an iPhone
allows them (table below). GitHub builds it and runs its tests on a Mac for every change
(`.github/workflows/ios.yml`). **It has not been tried on an iPhone yet.**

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

## Sign in

Hayz uses the same online server as Android (`https://hayz.shayanyousufzaiwork.workers.dev`), so chat
works on mobile data and Wi-Fi. Signing in with Google or email needs one file from Firebase, which
only the owner can download:

1. Open the [Firebase console](https://console.firebase.google.com), project **hayz-fbe13**.
2. **Project settings → General → Your apps → Add app → iOS**. Bundle ID: `com.projectx.pa.ios`.
   Leave the other boxes empty and skip the steps about the SDK.
3. Download **GoogleService-Info.plist** and put it in `ios app/Resources/` (next to `Fonts`).
   It holds no secret (like the values in `android/hayz.properties`), so it can be committed.
4. Google sign-in is already switched on for the Android app, so nothing else changes in Firebase.

Without the file the app still works, but offers the one-time pairing code instead of sign-in.

## How the iPhone app differs from Android

An iPhone allows less than Android does. Where it does not allow something, Hayz says so in the chat
instead of failing quietly.

| Thing | On iPhone |
|-------|-----------|
| "Hey Z" | Only while Hayz is open on screen, and only on iPhones whose speech recognition works without the internet. Hayz cannot listen in the background or replace Siri. Off until you switch on **Profile → Voice → Hands-free** |
| Reminders | iPhone notifications, also when Hayz is closed. Repeating ones (every day, weekday or week) are fine; an iPhone keeps at most 64 waiting at once, so with many repeating weekday reminders the furthest ones wait until Hayz is opened |
| Timers and alarms | Through Apple's AlarmKit: they ring even on silent. Needs iOS 26 or newer; older iPhones say so |
| Phone controls | Torch and battery work. Volume, silent mode, Wi-Fi and Bluetooth cannot be changed by any app; Hayz tells you where to switch them |
| Music controls | Only Apple's Music app. An iPhone does not let apps control Spotify or YouTube Music |
| Reading notifications aloud | Not possible: an iPhone never lets an app read other apps' notifications. Hayz says so |
| Ask about a photo | Take one or choose one from your photos; it goes to the AI only with your question |
| Calls | After your yes, the iPhone may ask you to tap **Call** |
| Text messages | After your yes, the message opens ready and you tap **Send** (an iPhone never lets an app send it alone, unlike D-016) |
| Opening apps | Only a fixed list (YouTube, Spotify, WhatsApp, Instagram, Maps and a few more) |
| WhatsApp | The contact's number must start with its country code, such as `+91` |
| Calendar events | Open ready in the iPhone's calendar sheet; you tap **Add** |
| Speaking | Hayz stops listening after a short pause. Urdu listening is probably not offered by Apple; the app then says so |
| Look | Mist (D-059), Ear wave icon (D-063) and the thumb-reach bar you slide along (D-064), as on Android |
| Going back | The back button, or swipe from the left edge |
| Turning the phone | Upright only |

## For whoever builds it

| Folder or file | What it holds |
|----------------|---------------|
| `Hayz/Core` | The app's rules, plain Swift, tested on a Mac. Mirrors the Kotlin files named at the top of each |
| `Hayz/App` | The screens |
| `Hayz/Phone` | Keychain, microphone and speech, "Hey Z", notifications, alarms, torch, music, camera, Google sign-in, contacts and phone actions |
| `Resources` | Copies of the cat pictures and fonts from `android/`, with the font licences |
| `test.sh` | Tests the rules, then talks to a temporary copy of the server with the practice AI |
| `build.sh` | Compiles for the Simulator as a check and makes `build/Hayz.ipa` |
| `preview.sh` | Runs the app on the Mac (Mac Catalyst) and saves a picture of each screen in `build/screens` |

Run them in this order: `./test.sh`, `./preview.sh`, `./build.sh` (`build.sh` empties `build/`).

There is no Xcode project: the scripts call the Swift compiler directly, so Xcode's large iOS download
is not needed. Needs Xcode 26 and, for the server tests, [uv](https://docs.astral.sh/uv/). The app needs
iOS 17 or newer. Change a rule in `android/` and the same rule here needs changing too.
