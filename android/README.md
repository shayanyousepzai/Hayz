# Hayz Android app

The phone app, originally built step by step from [`docs/09-SCREEN-PLAN.md`](../docs/09-SCREEN-PLAN.md)
and updated to the translucent glowing glass design, bottom bar, reference cat mascot, voice, and
phone actions (D-048 to D-055).

- **Screens:** **Home**, **Chat**, **Listening**, **History**, **Tools**, **Notes**, **Reminders**,
  **Memory**, **Setup** and **Profile / Settings**, with a bottom bar (**Home**, **History**, voice orb, **Tools**, **Profile**).
- **Connection & AI:** An **ONLINE** or **OFFLINE** label shows whether the phone can reach the
  Python backend on the computer (`GET /v1/health`), paired with a one-time code. **Profile**
  (Settings) can disconnect the phone, change the server address, switch **Appearance** (`Light` by
  default, `Dark`, or `System`), toggle **AI** on/off, toggle spoken replies, pick the voice
  language, view the privacy note, and **Delete all data**.
- **Chats, notes & privacy:** **Chat** talks to the practice AI or Gemini (set in `backend/.env`).
  Before the first AI message, the app shows where messages go. A message asking it to remember
  something stays on the phone (`MemoryPhrases.kt`). Chats, notes, reminders and memories are saved
  locally in Room (`ChatDatabase`, `NoteDatabase`, `ReminderDatabase` and `MemoryDatabase`, never in
  phone backups).
- **Offline commands, reminders & memory:** before anything is sent, the phone checks its own command
  list (`commands/OfflineRouter.kt`): the time and date, opening apps, alarms, timers, notes,
  reminders, memories, delete/forget, help, calls, texts and WhatsApp. A match is handled on the
  phone and marked **On this phone · not sent**. Reminders go off with a notification, even after the
  phone restarts. Memories are only on the phone and never go to the AI.
- **Voice & phone actions:** Tap-to-talk speech recognition, spoken replies, spoken yes/no
  confirmations (D-016, D-034), and phone actions (timers, alarms, calendar drafts, notes, calls,
  SMS, WhatsApp drafts, opening apps, and maps navigation). Messages in Urdu, Arabic and Hindi read
  in their own direction; the app's own words are English and stay left to right.

## Sign-in and the online server (D-065, D-066)

A new install talks to the online server, `https://hayz.shayanyousufzaiwork.workers.dev`
(set in [`hayz.properties`](hayz.properties)). The first time it opens, people sign in with
**Continue with Google** or with an **email and password** (email accounts must open the link
Firebase sends before they can chat). Firebase Authentication keeps the accounts and passwords; the
app and the server never see a password. "Use a pairing code instead" still works for your own
laptop server.

Until the four Firebase lines in `hayz.properties` are filled in, the app shows "Sign-in isn't set
up" and offers the pairing code.

### One-time Firebase setup (free, no card)

1. Open <https://console.firebase.google.com>, **Create a project** (any name, for example `hayz`).
   Google Analytics is not needed.
2. **Authentication → Get started → Sign-in method**: switch on **Email/Password**, and **Google**
   (pick a support email). Under Google, copy the **Web client ID**.
3. **Project settings → Your apps → Android**: package name `com.projectx.pa`, then **Add
   fingerprint** twice, with the two fingerprints of `app/hayz-shared.keystore`:
   - SHA-1: `DC:26:8B:F7:6E:F9:DD:0B:2E:56:46:D5:DA:55:DE:1B:30:1E:8D:ED`
   - SHA-256: `96:9C:BB:3E:FD:FB:CB:4F:3A:C6:87:D0:F6:7F:96:FB:D9:87:AE:28:DF:F2:9D:16:A9:17:A3:D2:02:9A:04:12`
4. In the same place, copy the **Project ID**, the **Web API key** and the **App ID**
   (`1:...:android:...`). You don't need to download `google-services.json`.
5. Put the four values in `hayz.properties`, and the Project ID in Cloudflare as the Worker setting
   `PA_FIREBASE_PROJECT_ID` (see [`worker/README.md`](../worker/README.md)). None of them are secret:
   they are inside every copy of the app.

The builds from GitHub Actions are signed with `app/hayz-shared.keystore`, a key kept in this
private repository on purpose, so Google sign-in works on every build. Replace it with a private
release key before Hayz is shared widely (and add that key's fingerprints in Firebase).

## Try it on your phone

You need Android 14 or newer, a USB cable that carries data, and **USB debugging** switched on
(Settings → About phone → tap **Build number** 7 times, then Developer options → USB debugging).

Every command goes in **PowerShell**. Paste one box at a time and press Enter.

1. Start the backend and leave that window open
   (first time only: do step 2 of [`backend/README.md`](../backend/README.md)).

   ```powershell
   cd $HOME\Hayz\backend
   ```

   ```powershell
   .\.venv\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8000 --no-server-header
   ```

2. Plug in the phone. If it asks **Allow USB debugging?**, tap **Allow**. Then, in a second
   PowerShell window, let the phone reach the laptop over the cable (repeat after every replug):

   ```powershell
   & "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reverse tcp:8000 tcp:8000
   ```

3. Install the app. The easy way: open the `android` folder in Android Studio and press the green
   **Run** button. Or from PowerShell:

   ```powershell
   cd $HOME\Hayz\android
   ```

   ```powershell
   $env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
   ```

   ```powershell
   .\gradlew.bat installDebug
   ```

4. Open **Hayz** on the phone. The first time, **Setup** opens. In the second PowerShell window make
   a one-time code, then type it on the phone and tap **Connect**:

   ```powershell
   cd $HOME\Hayz\backend
   ```

   ```powershell
   .\.venv\Scripts\python.exe -m app.cli pair
   ```

   The corner label should then say **ONLINE**. Unplug the cable, open **Settings** and press **Check
   connection**: it should say **OFFLINE**.
5. Move around: open **History** and **Settings** and come back with the arrow or your phone's back
   gesture. Type something on Home and tap the send arrow: **Chat** opens and the practice AI repeats it back.
   Stop the server and send again: it offers **Retry**. Close the app completely, open it and send
   from Home: the earlier messages are still there. **New chat** starts an empty one. In **History** tap
   a chat to open it; **Delete** and **Delete all** ask first.
6. Watch the cat: it moves, says **I'm offline** when the label is OFFLINE, and sleeps if you leave
   the app untouched for two minutes (a touch wakes it). With your phone's **Remove animations**
   setting on, it stays still.
7. In **Settings** try **Disconnect** (the phone then needs a new code). **Advanced** holds the server
   address: only `https://` addresses are accepted, apart from the testing address
   `http://127.0.0.1:8000`.
8. Switch **AI** off: the label says **AI OFF**, the cat sleeps and nothing can be sent. Switch it on
   again. **Delete all data** asks first, then removes chats and settings and disconnects (the AI
   switch stays as you left it).
9. Try the phone's own commands in Chat (they work even with the server stopped): `what time is it`,
   `set a timer for 1 minute`, `note buy milk` (then **Undo**), `remind me to stretch in 2 minutes`
   (allow notifications when asked, then wait for it, also with the app closed),
   `remember I parked on level 3`, `what do you remember about parking`, `forget parking`
   (**Delete** asks first), and `help`. Open **Tools → Reminders** and **Tools → Memory**. Restart the
   phone with a reminder a few minutes away: it should still go off. On the Reminders screen, **Allow
   exact timing** makes reminders go off on the minute.
10. Send a message in Urdu, Arabic or Hindi and check it reads correctly. Tap the dimmed microphone:
   it says voice comes later. In the phone's display settings make the text as large as it goes and
   look through the screens.

### No data cable? Use Wi-Fi

Put the phone and the PC on the same Wi-Fi. On the phone open Developer options → **Wireless
debugging**, switch it on, then tap **Pair device with pairing code**. It shows an address and a
6-digit code. On the PC, put that address after `pair`, then type the code when asked (first time
only):

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" pair ADDRESS:PORT
```

The main Wireless debugging screen shows a second address (a different port). Connect to it if the
phone does not appear by itself, then carry on from step 2 above:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" connect ADDRESS:PORT
```

Use this only on a Wi-Fi you trust, and switch **Wireless debugging** off when you are done.

`$HOME\Hayz` is where the project is on the Windows PC; change it if your copy is elsewhere (for example `$HOME\Desktop\projects\PROJECTX`).

## Tests

With `JAVA_HOME` set as above, this runs on the laptop and needs no phone:

```powershell
.\gradlew.bat testDebugUnitTest
```

## What is in here

| Path | What it is |
|------|-----------|
| `app/src/main/java/com/projectx/pa/MainActivity.kt` | Starts the app |
| `.../pa/ui/PaApp.kt` | Which screen is showing, and how they connect |
| `.../pa/ui/home/`, `chat/`, `history/`, `tools/`, `notes/`, `voice/`, `settings/`, `setup/` | Screens and voice UI |
| `.../pa/ui/common/` | Shared glass panes, bottom bar and components |
| `.../pa/ui/cat/` | Draws the cat and decides its mood |
| `.../pa/ui/navigation/` | Remembers which screens you opened, for going back |
| `.../pa/chat/` | Sends messages, keeps the current chat and saves chats on the phone |
| `.../pa/notes/` | Saves notes in their own Room database |
| `.../pa/reminders/` | Saves reminders, wakes the app with `AlarmManager`, shows the notification, schedules them again after a restart |
| `.../pa/memory/` | Saves memories in their own Room database (phone only, never sent) |
| `.../pa/commands/` | The offline command list, the time words it understands, and the phone's answers |
| `.../pa/ui/reminders/`, `ui/memory/` | The Reminders and Memory screens |
| `.../pa/actions/` | Phone action runners (apps, timers, alarms, calendar, maps, calls, SMS, WhatsApp) |
| `.../pa/contacts/` | On-phone contact lookup for calls and messages |
| `.../pa/voice/` | Speech recognition, text-to-speech and spoken confirmation |
| `.../pa/health/` | Asks the backend if it is there |
| `.../pa/connection/` | Setup, the locked key, the server address, Disconnect and the AI switch |
| `.../pa/settings/` | Delete all data |
| `app/src/debug/` | Test builds only: allows plain `http` to `127.0.0.1` and nowhere else |
| `app/schemas/` | The shape of each database, needed if they ever change. The first build after this change adds the reminders and memories ones; keep them in Git |
| `app/src/test/` | Unit tests for actions, chat, commands, connection, contacts, memory, notes, reminders, navigation, cat and voice |
| `gradle/libs.versions.toml` | Exact versions of the build tools and libraries |

## Brand assets

Source of truth is `branding/`. Nothing here is a redesign. Do not edit the cat pictures.

| Path | What it is |
|------|-----------|
| `app/src/main/java/com/projectx/pa/ui/theme/Color.kt` | Glass colours, light and dark (D-051, D-054, D-055) |
| `.../ui/theme/Appearance.kt` | Saved Light / Dark / System choice (D-053) |
| `.../ui/theme/Type.kt` | Space Grotesk and IBM Plex type scale |
| `.../ui/theme/Theme.kt` | `PaTheme { }`: wrap every screen in it |
| `.../ui/theme/MascotState.kt` | The ten cat states and their timings |
| `app/src/main/res/values/colors.xml`, `values-night/` | Same colours for non-Compose places |
| `app/src/main/res/font/` | Font files |
| `app/src/main/res/drawable-nodpi/` | Cat layers and reference-cat assets (`cat_ref*`) |
| `app/src/main/res/drawable/`, `mipmap-anydpi-v26/` | Launcher icon and notification icon |
| `licences/` | Font licences (SIL Open Font License 1.1) |

Package name `com.projectx.pa` is retained from the earlier working name (`D-049`, `D-056`); change
it before a public release if desired.

## Status

- Builds and unit tests were checked on the computer for each step; full end-to-end testing on the
  owner's Android phone is still pending (`D-045`).
- Fonts: Space Grotesk and IBM Plex Sans are single variable files. IBM Plex Mono and Silkscreen are
  one weight each. IBM Plex reserves the name "Plex": do not rename or modify the font files.
- Colour: the owner chose **Signal** (electric blue, cyan glow, deep ink) as final on 2026-11-28.
  Light mode is only a derived fallback until a light design is made. `PaTheme` defaults to dark.
  Type set A and the black cat with pale rim use the picks marked "My pick" in the guidelines.
