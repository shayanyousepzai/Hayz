# Hayz brand assets

Note: The current app mascot and launcher icon follow D-052 (reference-picture cat). The generated assets below are from the earlier Phase 1 exploration (kept for reference).

Start with `guidelines/brand-guidelines.html`.

| Folder | Contents |
|---|---|
| `mascot/character-sheet/` | Front, three-quarter, side and back views; five expressions |
| `mascot/<state>/` | Sprite sheets (light, dark), tintable layers, `animation.json`, preview GIFs |
| `logo/` | SVG and PNG marks, lockups, Android resources, store icon |
| `colour-system/` | `tokens.json`, contrast results |
| `typography/` | Type tokens and licence notes |
| `guidelines/` | The guidelines document |
| `source/` | Scripts that generate everything above |
| `concepts/` | Earlier sketches (dinosaur and cats), kept for reference |

## Status

- **Approved:** the black silhouette cat and its ten poses.
- **Proposed:** logo use, colour, typography, voice, motion.
- **Authorship:** the owner states (28 November 2026) that they drew the reference picture the cat follows.
- **Before commercial release:** run a trademark and similarity search; keep the original drawing as evidence.
- **Not started:** app integration, device testing, screen designs.

## Rebuild

Needs Python with Pillow. From `source/`:

```
python mascot.py
python logo.py
python system.py
python guidelines.py
```
