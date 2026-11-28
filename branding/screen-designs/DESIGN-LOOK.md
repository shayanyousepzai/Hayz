# App look: Signal (decided, D-038)

Dark-first, glowing and techy. The black cat is never changed (D-006); it sits inside a light halo.
Preview: open `premium-look-preview.html` in a browser (home, chat, and the spoken-yes call check).

## Colours (dark)

| Role | Value | Use |
|---|---|---|
| Background | `#07080C` | Screen base, with a faint blue glow at the top and a fine grid |
| Accent | `#7C9CFF` | Buttons, own chat bubbles, rings |
| Glow | `#38E1FF` | Highlights, status dots, small labels, mic button |
| On accent | `#0A1445` | Text on accent buttons |
| Text | `#EEF0F6` | Main text |
| Muted text | `#8D93A6` | Captions and mono labels |
| Warning | `#FFC15C` | "Needs your yes" states |
| Glass | white at 5-10% with a 1px white 10-15% edge | Cards, assistant bubbles, tiles |

Buttons and the mic use a diagonal gradient from glow to accent. The glow around them is the accent at about 55-70%.

## Type

Space Grotesk for titles, IBM Plex Sans for text, IBM Plex Mono for small capital labels such as `ONLINE` or `PHONE CALL`.
This follows type set A in `branding/typography`, decided in D-042 together with Silkscreen for tiny
status words.

## Screens in the preview

1. **Home:** cat with halo and rings, live voice wave, quick actions (timer, call, message, notes), big mic button.
2. **Chat:** gradient bubbles for the owner, glass bubbles for the assistant, small mono status tags.
3. **Call check:** name, number ending, and the "say yes or tap" buttons required by D-034.

## Not decided yet

- Light mode design: made later, before release (D-043). The older Ink & Signal light values in `colour-system/tokens.json` are a starting point.
- Spoken voice (Q-07). The cat's movement is decided (D-044).
- The older palettes in `tokens.json` stay as proposals; this note refines the dark side of Ink & Signal.
