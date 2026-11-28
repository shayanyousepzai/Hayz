# PROJECTX Android app

The first version of the phone app: one screen with a **Say hello** button. It asks the Python
backend on the laptop "are you there?" (`GET /v1/health`) and shows the answer.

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

4. Open **P.A.** on the phone and press **Say hello**. It should say **ONLINE**. Unplug the cable
   and press it again: it should say **OFFLINE**.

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
| `.../pa/ui/home/HomeScreen.kt` | The one screen |
| `.../pa/health/` | Asks the backend and remembers the answer |
| `app/src/debug/` | Test builds only: allows plain `http` to `127.0.0.1` and nowhere else |
| `app/src/test/` | Tests for the backend check |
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
