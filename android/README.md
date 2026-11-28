# Android app: theme and brand assets

The app itself (Gradle project, `AndroidManifest.xml`, first screen) is created in task B1-T10.
This folder holds the brand pieces so that task and B2-T01 can use them as they are.

Source of truth is `branding/`. Nothing here is a redesign. Do not edit the cat pictures.

| Path | What it is |
|------|-----------|
| `app/src/main/java/com/projectx/pa/ui/theme/Color.kt` | "Ink & Signal" colours, light and dark |
| `.../ui/theme/Type.kt` | Space Grotesk and IBM Plex type scale |
| `.../ui/theme/Theme.kt` | `PaTheme { }`: wrap every screen in it |
| `.../ui/theme/MascotState.kt` | The ten cat states and their timings |
| `app/src/main/res/values/colors.xml`, `values-night/` | Same colours for non-Compose places |
| `app/src/main/res/font/` | Font files |
| `app/src/main/res/drawable-nodpi/` | Cat layers for all ten states |
| `app/src/main/res/drawable/`, `mipmap-anydpi-v26/` | Launcher icon and notification icon |
| `licences/` | Font licences (SIL Open Font License 1.1) |

Package name `com.projectx.pa` is a placeholder; change it in B1-T10 if the app is named differently.

## Status

- Not yet compiled: there is no Gradle project until B1-T10. Colours were checked against
  `branding/colour-system/tokens.json` by script.
- Fonts: Space Grotesk and IBM Plex Sans are single variable files. IBM Plex Mono and Silkscreen are
  one weight each. IBM Plex reserves the name "Plex": do not rename or modify the font files.
- Colour, type, voice and motion are still labelled "proposed" in `branding/`. This PR uses the
  picks marked "My pick" in the guidelines.
