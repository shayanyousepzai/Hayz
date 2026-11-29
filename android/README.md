# PROJECTX Android app

The phone app, built step by step from [`docs/09-SCREEN-PLAN.md`](../docs/09-SCREEN-PLAN.md). So far
(all 8 steps): simple **Home**, **Chat**, **History** and **Settings** screens, an **ONLINE** or
**OFFLINE** label that shows whether the phone can reach the Python backend on the computer
(`GET /v1/health`), the cat, and the one-time **Setup** that connects the phone to the backend with a
code. **Settings** can disconnect the phone and change the server address. **Chat** talks to the practice
AI. Chats are saved on the phone (never in phone backups) and **New chat** starts a fresh one.
**History** lists past chats to open, continue or delete, one at a time or all together.
Before the first message the app shows where messages go. A message asking it to remember something
stays on the phone (Memory is not built yet).
**Settings** also has an **AI** switch (off means the app sends nothing over the network), a privacy
note and **Delete all data**. A dimmed microphone on Home marks where voice will go. Messages in Urdu,
Arabic and Hindi read in their own direction; the app's own words are English and stay left to right.

## Try it on your phone

You need Android 14 or newer, a USB cable that carries data, and **USB debugging** switched on
(Settings → About phone → tap **Build number** 7 times, then Developer options → USB debugging).

Every command goes in **PowerShell**. Paste one box at a time and press Enter.

1. Start the backend and leave that window open
   (first time only: do step 2 of [`backend/README.md`](../backend/README.md)).

   ```powershell
   cd $HOME\PROJECTX\backend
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
   cd $HOME\PROJECTX\android
   ```

   ```powershell
   $env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
   ```

   ```powershell
   .\gradlew.bat installDebug
   ```

4. Open **P.A.** on the phone. The first time, **Setup** opens. In the second PowerShell window make
   a one-time code, then type it on the phone and tap **Connect**:

   ```powershell
   cd $HOME\PROJECTX\backend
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
9. Send a message in Urdu, Arabic or Hindi and check it reads correctly. Tap the dimmed microphone:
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

`$HOME\PROJECTX` is where the project is on the Windows PC; change it if your copy is elsewhere.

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
| `.../pa/ui/home/`, `chat/`, `history/`, `settings/`, `setup/` | One folder per screen |
| `.../pa/ui/common/` | Pieces of the Signal look that the screens share |
| `.../pa/ui/cat/` | Draws the cat and decides its mood |
| `.../pa/ui/navigation/` | Remembers which screens you opened, for going back |
| `.../pa/chat/` | Sends messages, keeps the current chat and saves chats on the phone |
| `.../pa/health/` | Asks the backend if it is there |
| `.../pa/connection/` | Setup, the locked key, the server address, Disconnect and the AI switch |
| `.../pa/settings/` | Delete all data |
| `app/src/debug/` | Test builds only: allows plain `http` to `127.0.0.1` and nowhere else |
| `app/schemas/` | The shape of the saved-chats database, needed if it ever changes |
| `app/src/test/` | Tests for the connection, chat, going between screens, and the cat |
| `gradle/libs.versions.toml` | Exact versions of the build tools and libraries |

## Brand assets

Source of truth is `branding/`. Nothing here is a redesign. Do not edit the cat pictures.

| Path | What it is |
|------|-----------|
| `app/src/main/java/com/projectx/pa/ui/theme/Color.kt` | "Signal" colours (dark-first) |
| `.../ui/theme/Type.kt` | Space Grotesk and IBM Plex type scale |
| `.../ui/theme/Theme.kt` | `PaTheme { }`: wrap every screen in it |
| `.../ui/theme/MascotState.kt` | The ten cat states and their timings |
| `app/src/main/res/values/colors.xml`, `values-night/` | Same colours for non-Compose places |
| `app/src/main/res/font/` | Font files |
| `app/src/main/res/drawable-nodpi/` | Cat layers for all ten states |
| `app/src/main/res/drawable/`, `mipmap-anydpi-v26/` | Launcher icon and notification icon |
| `licences/` | Font licences (SIL Open Font License 1.1) |

Package name `com.projectx.pa` is a placeholder; change it before a release if the app is named
differently.

## Status

- Builds and its tests pass. Colours were checked against `branding/colour-system/tokens.json` by
  script.
- Fonts: Space Grotesk and IBM Plex Sans are single variable files. IBM Plex Mono and Silkscreen are
  one weight each. IBM Plex reserves the name "Plex": do not rename or modify the font files.
- Colour: the owner chose **Signal** (electric blue, cyan glow, deep ink) as final on 2026-11-28.
  Light mode is only a derived fallback until a light design is made. `PaTheme` defaults to dark.
  Type set A and the black cat with pale rim use the picks marked "My pick" in the guidelines.
