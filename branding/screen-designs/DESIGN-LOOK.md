# App look: Glass (D-048)

- White glass in light mode, black glass in dark mode; the phone's setting chooses.
- Panes are see-through with a lit edge, over soft white and pale blue-grey light. No real blur and no extra library.
- No purple (D-051). The voice orb is white with ice blue, mint and silver; buttons and icons are graphite in light mode and white in dark mode.
- Colours live in `android/app/src/main/java/com/projectx/pa/ui/theme/Color.kt`; shared pieces in `ui/common/SignalComponents.kt`.
- The cat art and fonts are unchanged.

---

The earlier "Calm" look is kept below for history.

# App look: Calm (decided, D-047)

Replaces the Signal glow look (D-038). The owner found it "AI slop" and asked for something
premium, beautiful and human, like the apps of the big AI assistants, without being fancy.

## The idea in one line

Paper and ink. The screens stay quiet so the black cat is the one character on them.

## Rules

1. **Flat.** No glow, no gradients, no glass, no rings or halos, no background grid.
2. **Ink buttons.** The main button is solid ink on paper (paper on ink in dark mode). One per screen.
   Quiet buttons are white with a hairline edge.
3. **Colour means something.** Green dot for online, amber for warnings, red for errors, blue for links.
   Never decoration.
4. **Chat reads like a note.** Your messages sit in a soft grey bubble on the right. Replies are plain
   text on the page, with no bubble.
5. **Plain words, normal case.** "Online", "Practice AI". No capitals-in-a-pill labels, no code font
   for labels. The code font is only for the Setup command and code.
6. **Follows the phone.** Light when the phone is light, dark when it is dark.
7. **The cat is never changed** (D-006). It stands on the page with nothing behind it; in dark mode
   it keeps its pale outline so it can be seen.

## Colours

| Role | Light | Dark | Use |
|---|---|---|---|
| Background | `#F7F6F3` | `#161514` | Every screen. Warm, never pure white or pure black |
| Surface | `#FFFFFF` | `#1F1E1C` | Cards, the message box, quiet buttons |
| Surface alt | `#EFEDE8` | `#2A2926` | Your chat bubbles, labels, the microphone button |
| Text | `#1B1A18` | `#EDEBE7` | Main text |
| Muted text | `#66625C` | `#A29E97` | Captions, the cat's words, dates |
| Primary | `#1B1A18` | `#EDEBE7` | Main button and send button |
| On primary | `#FFFFFF` | `#161514` | Text on the main button |
| Accent | `#3553C1` | `#9DB0FF` | Links only. A selected message box gets a darker grey edge instead |
| Outline | `#E2DFD8` | `#353330` | Hairline edges |
| Success | `#2D7A4B` | `#7CC89B` | Online dot |
| Warning | `#8A5800` | `#E8B661` | Warnings |
| Error | `#B3261E` | `#F2958C` | Errors |

The code copy of these is `android/app/src/main/java/com/projectx/pa/ui/theme/Color.kt`.

## Type (fonts as D-042)

- **IBM Plex Sans** for almost everything: titles (semi-bold), text, buttons, labels.
- **Space Grotesk**, medium weight, only for the big greeting and empty-screen titles.
- **IBM Plex Mono** only for the Setup command and code.

## Shapes

Rounded but not bubbly: cards 20 dp, list rows 18 dp, buttons and the message box fully round.
Screen edges 20 dp. No shadows.

## Screenshots

Before (Signal) and after (Calm, light and dark) from the emulator are in [`screens/`](screens/).
The chats there use the practice AI, so the replies say "Fake reply".
