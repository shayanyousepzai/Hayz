"""Proposed colour, type, voice and motion data. Run: python system.py

Writes the token files. Everything here is a proposal until the owner approves
it; only the mascot drawings have been approved.
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

ROLES = ("background", "surface", "text", "textMuted", "primary", "onPrimary",
         "outline", "success", "warning", "error",
         "mascot", "mascotDetail", "mascotRim", "mascotMark", "mascotMuted")

_MASCOT_LIGHT = ["#0A0A0B", "#FFFFFF", None, "#0A0A0B", "#85858F"]
_MASCOT_DARK = ["#0A0A0B", "#FFFFFF", "#E8E8EC", "#E8E8EC", "#85858F"]


def _theme(values, mascot):
    return dict(zip(ROLES, values + mascot))


PALETTES = {
    "ink-signal": {
        "name": "Ink & Signal", "pick": True,
        "why": "The cat is black and white, so the interface stays neutral and one cobalt blue marks "
               "what you can tap. Blue sits well away from the success, warning and error colours.",
        "light": _theme(["#F6F6F6", "#FFFFFF", "#0A0A0B", "#55555E", "#2B50D8", "#FFFFFF",
                         "#C9C9D0", "#17703F", "#855000", "#B3213A"], _MASCOT_LIGHT),
        "dark": _theme(["#101013", "#1D1D22", "#F1F1F3", "#A9A9B3", "#9DB4FF", "#0A1445",
                        "#3A3A43", "#6FD99A", "#FFC15C", "#FF8590"], _MASCOT_DARK),
    },
    "charcoal-ember": {
        "name": "Charcoal & Ember", "pick": False,
        "why": "The charcoal and orange from your earlier project PDF. Warm and lively. Orange sits "
               "near the warning colour.",
        "light": _theme(["#F7F3EF", "#FFFFFF", "#1A1A1F", "#5E5751", "#A8470B", "#FFFFFF",
                         "#D5CCC4", "#17703F", "#6F5800", "#A81E4B"], _MASCOT_LIGHT),
        "dark": _theme(["#17171A", "#232327", "#F4F0EC", "#B3ADA6", "#FF8A3D", "#2A1000",
                        "#44444A", "#6FD99A", "#F5D45A", "#FF7A9C"], _MASCOT_DARK),
    },
    "paper-moss": {
        "name": "Paper & Moss", "pick": False,
        "why": "Warm paper with a moss and lime accent. Calm and unusual for an assistant. Success "
               "moves to teal so it is not confused with the accent.",
        "light": _theme(["#F4F1E8", "#FFFDF7", "#14140F", "#57564A", "#466612", "#FFFFFF",
                         "#CFCBB9", "#0F6670", "#855000", "#B3213A"], _MASCOT_LIGHT),
        "dark": _theme(["#12130E", "#1F2018", "#F2F1E6", "#ABAA9A", "#C5E86C", "#1D2900",
                        "#3C3D30", "#6AD6E0", "#FFC15C", "#FF8590"], _MASCOT_DARK),
    },
}

TYPE_SETS = {
    "A": {"pick": True, "name": "Grotesk & Plex",
          "display": "Space Grotesk", "heading": "Space Grotesk", "body": "IBM Plex Sans",
          "label": "IBM Plex Sans", "mono": "IBM Plex Mono", "pixel": "Silkscreen",
          "why": "Squared, confident headings echo the pixel grid without imitating it. Plex stays "
                 "clear at small sizes and comes with a matching mono."},
    "B": {"pick": False, "name": "Outfit & DM",
          "display": "Outfit", "heading": "Outfit", "body": "DM Sans",
          "label": "DM Sans", "mono": "DM Mono", "pixel": "Tiny5",
          "why": "Round and friendly. Softer than the cat's hard edges."},
    "C": {"pick": False, "name": "Bricolage & Figtree",
          "display": "Bricolage Grotesque", "heading": "Bricolage Grotesque", "body": "Figtree",
          "label": "Figtree", "mono": "JetBrains Mono", "pixel": "Pixelify Sans",
          "why": "The most characterful headings. Louder next to a quiet mascot."},
}

# role: (family key, size sp, line height sp, weight, sample)
TYPE_SCALE = {
    "displaySmall": ("display", 36, 44, 700, "Good evening"),
    "headlineSmall": ("heading", 24, 32, 700, "What should I remember?"),
    "titleMedium": ("heading", 16, 24, 700, "Today"),
    "bodyLarge": ("body", 16, 24, 400, "Your reminder is set for 6 pm."),
    "bodyMedium": ("body", 14, 20, 400, "I can edit or delete anything I remember."),
    "labelLarge": ("label", 14, 20, 600, "Permissions · Memory · Settings"),
    "labelSmall": ("label", 11, 16, 600, "LAST SYNCED 18:04"),
    "mono": ("mono", 13, 18, 400, "reminder.create 18:00"),
    "pixelAccent": ("pixel", 12, 16, 400, "LISTENING"),
}

VOICES = {
    "Quiet Cat": {"pick": True, "Idea": "Calm, brief, dry wit",
                  "Greeting": "Evening. Two things left today.",
                  "Confirmation": "Done. 6 pm.",
                  "Error": "That didn't work. Maps didn't answer. Try again?",
                  "Offline": "I'm offline. Reminders, notes and opening apps still work."},
    "Warm Companion": {"pick": False, "Idea": "Friendly, a little chattier",
                       "Greeting": "Good evening. You have two things left. Shall we start?",
                       "Confirmation": "All set. I'll remind you at six.",
                       "Error": "Maps isn't answering. Want me to try once more?",
                       "Offline": "No connection right now, but reminders and notes are fine."},
    "Sly Cat": {"pick": False, "Idea": "Mischievous, more attitude",
                "Greeting": "Oh, you're back. Two things are still waiting.",
                "Confirmation": "Handled. You're welcome.",
                "Error": "Maps ignored me. Rude. Again?",
                "Offline": "No internet. I'll do what I can the old way."},
}

VOICE_SPEC = {
    "Personality": "Intelligent, calm, friendly, slightly witty. Confident without showing off.",
    "Conversational style": "Lead with the result. Up to two short sentences aloud, more on screen. "
                            "One question at a time. Plain words.",
    "Pace": "Unhurried. Start with Android speech rate 0.98 and pitch 1.0, then tune by ear on the phone.",
    "Emotional range": "Content, attentive, curious, quietly pleased, gently sorry. Never gushing, "
                       "alarmed or sulky.",
    "Wit": "At most one light touch in a reply, aimed at the task and never at the person. None for "
           "errors that lose data, privacy, money, health or anything upsetting.",
    "Honesty": "Never says something happened until the app has confirmed it. Says what it cannot do.",
    "Cat references": "The art carries the cat. No meows or cat puns in replies.",
}

DIALOGUE = [
    ("Greeting", "", "Morning. One meeting at ten, nothing else yet."),
    ("Confirmation", "Remind me to call home at 6.", "Done. 6 pm."),
    ("Clarifying", "Message Sam that I'm late.", "Which Sam: Sam Ali or Sam Roy?"),
    ("Sensitive action", "The first one.", "Ready for Sam Ali: “Running late.” Send it?"),
    ("Success", "Yes.", "Sent."),
    ("Error", "Take me home.", "Maps didn't respond. I can try again or show the address."),
    ("Cannot do", "Pay my electricity bill.", "I can't make payments. I can open the app for you."),
    ("Offline", "What's the news?", "I'm offline, so I can't check. Reminders and notes still work."),
    ("Memory", "Remember I park on level 3.", "Saved: parking is level 3. You can remove it in Memory."),
]

STATE_NOTES = {   # state: (trigger, movement)
    "idle": ("Waiting", "Breathes, blinks, flicks the tail tip"),
    "listening": ("Microphone open", "Sound waves arrive"),
    "thinking": ("Request being processed", "Dots rise one by one"),
    "speaking": ("Speech playing", "Mouth opens and closes; follow speech progress where available"),
    "success": ("Task confirmed done", "Crouch, leap, sparkle, land. Plays once"),
    "error": ("Task failed or unclear", "Head tilts, one blink. Plays once and holds"),
    "sleeping": ("Inactive for a while", "Zs appear, slow breath"),
    "excited": ("Something worth noticing", "Two hops. Plays once"),
    "working": ("Carrying out a multi-step task", "Laptop mark pulses, blink"),
    "offline": ("No connection", "Tail tip moves, cross flashes"),
}


def luminance(h):
    v = [int(h[i:i + 2], 16) / 255 for i in (1, 3, 5)]
    r, g, b = [c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4 for c in v]
    return 0.2126 * r + 0.7152 * g + 0.0722 * b


def contrast(a, b):
    hi, lo = sorted((luminance(a), luminance(b)), reverse=True)
    return (hi + 0.05) / (lo + 0.05)


def checks(theme):
    """(pair, ratio, minimum) for every pairing the interface relies on."""
    out = []
    for role in ("text", "textMuted", "primary", "success", "warning", "error"):
        for ground in ("background", "surface"):
            out.append((f"{role} on {ground}", contrast(theme[role], theme[ground]), 4.5))
    out.append(("onPrimary on primary", contrast(theme["onPrimary"], theme["primary"]), 4.5))
    edge = theme["mascotRim"] or theme["mascot"]
    for ground in ("background", "surface"):
        out.append((f"mascot edge on {ground}", contrast(edge, theme[ground]), 3.0))
        out.append((f"status mark on {ground}", contrast(theme["mascotMark"], theme[ground]), 3.0))
        out.append((f"muted mark on {ground}", contrast(theme["mascotMuted"], theme[ground]), 3.0))
    return out


def main():
    failures, lines = [], ["# Contrast results", "", "Computed with the WCAG 2.x formula.", ""]
    for key, p in PALETTES.items():
        for mode in ("light", "dark"):
            lines += [f"## {p['name']}, {mode}", "", "| Pair | Ratio | Needs |", "|---|---|---|"]
            for pair, ratio, need in checks(p[mode]):
                lines.append(f"| {pair} | {ratio:.2f} | {need} |")
                if ratio < need:
                    failures.append(f"{key} {mode} {pair} {ratio:.2f} < {need}")
            lines.append("")
    colour = ROOT / "colour-system"
    (colour / "contrast.md").write_text("\n".join(lines), encoding="utf-8")
    (colour / "tokens.json").write_text(json.dumps({
        "status": "proposed, not yet approved", "default": "ink-signal",
        "palettes": {k: {"name": p["name"], "light": p["light"], "dark": p["dark"]}
                     for k, p in PALETTES.items()},
    }, indent=2), encoding="utf-8")

    typ = ROOT / "typography"
    scale = {role: {"family": fam, "sizeSp": s, "lineHeightSp": lh, "weight": w}
             for role, (fam, s, lh, w, _) in TYPE_SCALE.items()}
    (typ / "type-tokens.json").write_text(json.dumps({
        "status": "proposed, not yet approved", "default": "A",
        "sets": {k: {r: v[r] for r in ("name", "display", "heading", "body", "label", "mono", "pixel")}
                 for k, v in TYPE_SETS.items()},
        "scale": scale,
    }, indent=2), encoding="utf-8")
    (typ / "licences.md").write_text(
        "# Font licences\n\nAll twelve families listed in `type-tokens.json` have an `OFL.txt` in "
        "https://github.com/google/fonts/tree/main/ofl naming the SIL Open Font License 1.1. Only the "
        "header of each file was read.\n\n- IBM Plex Sans and Mono declare the Reserved Font Name "
        "\"Plex\": a modified or subsetted build may not use that name.\n- No font file is stored in "
        "this project. Before shipping, add the chosen files with their OFL.txt.\n", encoding="utf-8")
    print("\n".join(failures) if failures else "all contrast checks pass")


if __name__ == "__main__":
    main()
