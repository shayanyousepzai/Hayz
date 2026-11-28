"""Build guidelines/brand-guidelines.html (one self-contained file).

Run after mascot.py, logo.py and system.py.
"""
import base64
import json
from html import escape
from pathlib import Path

import mascot as M
import system as S

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "guidelines" / "brand-guidelines.html"


def uri(path):
    kind = {"png": "png", "gif": "gif", "svg": "svg+xml"}[path.suffix[1:]]
    return f"data:image/{kind};base64,{base64.b64encode(path.read_bytes()).decode()}"


def img(path, alt, cls="px", width=None):
    w = f' style="width:{width}px"' if width else ""
    return f'<img class="{cls}" src="{uri(ROOT / path)}" alt="{escape(alt)}"{w}>'


def table(head, rows):
    h = "".join(f"<th>{c}</th>" for c in head)
    b = "".join("<tr>" + "".join(f"<td>{c}</td>" for c in r) + "</tr>" for r in rows)
    return f'<div class="scroll"><table><tr>{h}</tr>{b}</table></div>'


def tag(approved):
    return ('<span class="tag ok">Approved drawing</span>' if approved
            else '<span class="tag">Proposed</span>')


def mascot_section():
    return f"""<section><h2>Mascot {tag(True)}</h2>
<p>A flat black pixel cat with two white slit eyes and an upright tail. No outline, shading or texture.
Drawn on a 40 px grid and exported on a 44 px frame. The ten poses were approved; sound lines and
sparkles have since been thickened, and the front view, side view and curious expression are new drawings
for your review.</p>
<h3>Character sheet</h3>
{img("mascot/character-sheet/character-sheet-light.png", "Character sheet on light", "wide")}
{img("mascot/character-sheet/character-sheet-dark.png", "Character sheet on dark", "wide")}
<h3>Keep it consistent</h3><ul>
<li>Eyes are the main expression: slit neutral, tall wide listening, caret happy, dash resting.</li>
<li>Ears stay the same shape. Curiosity and confusion come from a head tilt and uneven eyes.</li>
<li>No colour on the cat other than ink, white eyes and the pale rim on dark backgrounds.</li>
<li>Scale by whole multiples with nearest-neighbour sampling. Never rotate, smooth or stretch.</li>
<li>Show the animated cat at 88 dp or larger. Below that use the head or the status-bar mark.</li></ul></section>"""


def motion_section():
    cards, rows = [], []
    for name, (trigger, move) in S.STATE_NOTES.items():
        meta = json.loads((ROOT / "mascot" / name / "animation.json").read_text())
        cards.append(f'<figure><picture>'
                     f'<source srcset="{uri(ROOT / "mascot" / name / "preview-dark.gif")}" media="(prefers-color-scheme: dark)">'
                     f'{img(f"mascot/{name}/preview-light.gif", name + " animation")}</picture>'
                     f'<figcaption>{name}</figcaption></figure>')
        rows.append([name, trigger, move, meta["frames"],
                     " / ".join(map(str, meta["durationsMs"])), "loop" if meta["loop"] else "once"])
    return f"""<section><h2>States and motion {tag(False)}</h2>
<div class="grid">{''.join(cards)}</div>
{table(["State", "When", "Movement", "Frames", "Milliseconds", "Play"], rows)}
<h3>Transitions</h3>
<p>idle → listening → thinking → working (only for multi-step tasks) → speaking → success or error → idle.
Offline replaces idle without a connection. Idle becomes sleeping after about 60 seconds without input.</p>
<ul><li>Change state with a hard cut. Success may start with its crouch frame as anticipation.</li>
<li>Pause when the screen is off or the cat is not visible.</li>
<li>When the phone's remove-animations setting is on, show the rest frame named in animation.json.</li>
<li>Never let animation delay a reply.</li></ul></section>"""


def logo_section():
    def tile(path, label, bg):
        return f'<figure style="background:{bg}">{img(path, label, "mark")}<figcaption>{label}</figcaption></figure>'
    light, dark = "#F6F6F6", "#101013"
    tiles = "".join([
        tile("logo/svg/mascot-primary-light.svg", "Primary", light),
        tile("logo/svg/mascot-primary-dark.svg", "Primary on dark", dark),
        tile("logo/svg/mascot-primary-mono-black.svg", "One colour, black", "#FFFFFF"),
        tile("logo/svg/mascot-primary-mono-white.svg", "One colour, white", "#2B50D8"),
        tile("logo/svg/mascot-icon-light.svg", "Head icon", light),
        tile("logo/svg/mascot-icon-dark.svg", "Head icon on dark", dark),
        tile("logo/svg/mascot-tiny-mono-black.svg", "Status-bar mark", "#FFFFFF"),
        tile("logo/svg/mascot-tiny-mono-white.svg", "Status-bar mark on dark", dark)])
    uses = [["App icon", "Full cat on off-white (adaptive icon, with themed monochrome layer)"],
            ["Notification and status bar", "12-unit mark, alpha only"],
            ["Mobile navigation (24–40 dp)", "Head icon"],
            ["Website header", "Horizontal lockup, 32–48 px high"],
            ["Promotion and presentation", "Primary full cat, as SVG"]]
    return f"""<section><h2>Logo system {tag(False)}</h2>
<p><b>Authorship.</b> The owner states (28 November 2026) that they drew the reference picture the idle cat
follows. Keep the original file as evidence. No trademark or similarity search has been done yet.</p>
<div class="grid">{tiles}</div>
<h3>Wordmark and lockup</h3>
<p>The product has no name, so the lockup holds an empty slot reading “yourname”. Set the final name in the
heading face, bold, lower case, letter spacing −1%, with cap height near half the mark's height, then convert
it to outlines. The preview below uses a fallback typeface. The gap between mark and name is 8 grid units on the 17-unit-high head.</p>
{img("logo/wordmark/lockup-horizontal-light.svg", "Lockup on light", "wide")}
{img("logo/wordmark/lockup-horizontal-dark.svg", "Lockup on dark", "wide")}
<h3>App icon</h3>{img("logo/app-icon-preview.png", "Icon masks", "wide")}
<p>Layers are 108 dp, the mask shows about 72 dp, and everything stays inside the 66 dp safe circle
(<a href="https://developer.android.com/develop/ui/compose/system/icon_design_adaptive">Android adaptive icons</a>).</p>
<h3>Where each mark goes</h3>{table(["Place", "Use"], uses)}
<h3>Rules</h3><ul><li>Clear space: at least 4 grid units on every side.</li>
<li>Minimum: full cat 32 px high, head 17 px, status mark 24 dp box.</li>
<li>No outlines, gradients, shadows, rotation or busy photo backgrounds.</li></ul></section>"""


def colour_section():
    blocks = []
    for p in S.PALETTES.values():
        modes = []
        for mode in ("light", "dark"):
            t = p[mode]
            rows = ""
            for role in S.ROLES:
                if t[role] is None:
                    continue
                against = t["primary"] if role == "onPrimary" else t["background"]
                note = "" if role in ("background", "surface", "outline", "mascot", "mascotDetail") \
                    else f"{S.contrast(t[role], against):.1f}:1"
                rows += (f'<div class="sw"><i style="background:{t[role]}"></i><span>{role}</span>'
                         f'<code>{t[role]}</code><span>{note}</span></div>')
            demo = (f'<div class="demo" style="background:{t["surface"]};color:{t["text"]}">'
                    f'{img(f"mascot/character-sheet/view-three-quarter-{mode}.png", "cat", "px", 88)}'
                    f'<div><b>Reminder set</b><br><span style="color:{t["textMuted"]}">Today, 6 pm</span><br>'
                    f'<span class="btn" style="background:{t["primary"]};color:{t["onPrimary"]}">Undo</span></div></div>')
            modes.append(f'<div class="theme" style="background:{t["background"]};color:{t["text"]}">'
                         f'<b>{mode.title()}</b>{demo}{rows}</div>')
        pick = " <span class='tag pick'>My pick</span>" if p["pick"] else ""
        blocks.append(f'<h3>{p["name"]}{pick}</h3><p>{p["why"]}</p><div class="two">{"".join(modes)}</div>')
    return f"""<section><h2>Colour {tag(False)}</h2>{''.join(blocks)}
<h3>Dark mode: choose one</h3>{img("mascot/dark-mode-options.png", "Black cat with rim compared with pale cat", "wide")}
<p>The default is the black cat with a pale rim. The pale cat is made by tinting the cat layer with the text
colour and hiding the detail and rim layers.</p></section>"""


def type_section():
    blocks = []
    for key, t in S.TYPE_SETS.items():
        rows = ""
        for role, (fam, size, line, weight, sample) in S.TYPE_SCALE.items():
            rows += (f'<div class="type"><span>{role} · {t[fam]} · {size}/{line}</span>'
                     f'<div style="font-family:\'{t[fam]}\';font-size:{size}px;line-height:{line}px;'
                     f'font-weight:{weight}">{escape(sample)}</div></div>')
        pick = " <span class='tag pick'>My pick</span>" if t["pick"] else ""
        blocks.append(f'<h3>{key}. {t["name"]}{pick}</h3><p>{t["why"]}</p>{rows}')
    roles = [["Display", "Greetings and large moments"], ["Heading", "Screen and card titles"],
             ["Body", "Everything people read"], ["Label", "Buttons, tabs, settings"],
             ["Mono", "Commands, times, technical detail"],
             ["Pixel", "Tiny status words only, never sentences"]]
    return f"""<section><h2>Typography {tag(False)}</h2>{table(["Role", "Job"], roles)}{''.join(blocks)}
<p>All families are listed under the SIL Open Font License 1.1 in the Google Fonts repository. IBM Plex
reserves the name “Plex” for unmodified builds. Font files are not bundled yet.</p></section>"""


def voice_section():
    options = [[f'<b>{n}</b>' + (" <span class='tag pick'>My pick</span>" if v["pick"] else ""),
                v["Idea"], v["Greeting"], v["Confirmation"], v["Error"], v["Offline"]]
               for n, v in S.VOICES.items()]
    spec = [[k, v] for k, v in S.VOICE_SPEC.items()]
    talk = [[m, u or "—", a] for m, u, a in S.DIALOGUE]
    engines = [
        ['<a href="https://developer.android.com/reference/android/speech/tts/TextToSpeech">Android TextToSpeech</a> (start here)',
         "Built in; pitch, rate and voice selection", "Quality and voices depend on the phone. Not yet checked on yours."],
        ['<a href="https://huggingface.co/hexgrad/Kokoro-82M">Kokoro-82M</a> on device',
         "Same voice on every phone; Apache 2.0 weights", "Larger and heavier; usual phonemiser espeak-ng is GPL."],
        ['<a href="https://github.com/OHF-Voice/piper1-gpl">Piper</a>', "Fast and offline",
         "GPL-3.0 engine; licence varies per voice."]]
    return f"""<section><h2>Voice {tag(False)}</h2>
<h3>Three options</h3>{table(["Voice", "Idea", "Greeting", "Confirmation", "Error", "Offline"], options)}
<h3>Quiet Cat in detail</h3>{table(["Aspect", "Rule"], spec)}
<h3>Sample dialogue</h3>{table(["Moment", "Person", "Assistant"], talk)}
<h3>Personality and engine stay separate</h3>
<p>Wording and pacing belong to the product. The app speaks through a small voice interface (speak, stop,
progress, list voices) that does not know which AI provider wrote the text, so either can be replaced.
Offline replies are short pre-written lines in the same voice.</p>
{table(["Engine", "For", "Watch out"], engines)}</section>"""


def build_section():
    return """<section><h2>Using the assets in Android</h2><ul>
<li><code>logo/android/res/</code> holds the adaptive icon, themed monochrome layer, status-bar icon
(<code>ic_stat_cat</code>) and sprite sheets in <code>drawable-nodpi</code>.</li>
<li>Each state has five sheets: cat, detail, marks, muted and rim. Draw them in the order rim, cat, detail,
marks, muted. Tint them with <code>mascotRim</code>, <code>mascot</code>, <code>mascotDetail</code>,
<code>mascotMark</code> and <code>mascotMuted</code>. Light themes have no rim.</li>
<li>The launcher background follows the default palette; rerun <code>logo.py</code> if you pick another.</li>
<li>Draw sprites with <code>FilterQuality.None</code>, sized to a whole multiple of 44 physical pixels.</li>
<li>Frame timings are in each state's <code>animation.json</code>.</li>
<li>Put colours, type and sizes in one theme layer, generated from the two token files.</li></ul>
<h3>Not done yet</h3><ul><li>No Android project exists, so nothing is integrated or tested on a device.</li>
<li>No Android SDK was found at the default location. Resource files parse as XML but have not been compiled.</li>
<li>No bitmap launcher icons for Android versions before 8; the minimum version is undecided.</li>
<li>Animations were checked as still frames and by their timings, not watched on a device.</li>
<li>Font files are not bundled; only their licence headers were read.</li>
<li>Home, conversation, voice, memory, settings and privacy screens are not designed.</li>
<li>No trademark or similarity search has been done.</li></ul></section>"""


def main():
    families = sorted({t[r] for t in S.TYPE_SETS.values()
                       for r in ("display", "heading", "body", "label", "mono", "pixel")})
    weighted = {"Space Grotesk", "IBM Plex Sans", "Outfit", "DM Sans", "Bricolage Grotesque", "Figtree"}
    link = "&".join("family=" + f.replace(" ", "+") + (":wght@400;600;700" if f in weighted else "")
                    for f in families)
    body = "".join([mascot_section(), motion_section(), logo_section(), colour_section(),
                    type_section(), voice_section(), build_section()])
    page = f"""<!doctype html><html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><title>Pixel Cat Guidelines</title>
<link href="https://fonts.googleapis.com/css2?{link}&display=swap" rel="stylesheet">
<style>
:root{{--page:#f6f6f6;--card:#fff;--ink:#0a0a0b;--mute:#55555e;--line:#dcdce2;--link:#2b50d8}}
@media (prefers-color-scheme:dark){{:root{{--page:#101013;--card:#1d1d22;--ink:#f1f1f3;--mute:#a9a9b3;--line:#34343c;--link:#9db4ff}}}}
*{{box-sizing:border-box}}body{{margin:0;padding:32px 16px 64px;background:var(--page);color:var(--ink);font:15px/1.6 'IBM Plex Sans',system-ui,sans-serif}}
main{{max-width:1040px;margin:0 auto}}h1,h2{{font-family:'Space Grotesk',system-ui;line-height:1.15}}h1{{font-size:38px;margin:0 0 8px}}
h3{{margin:28px 0 8px}}section{{background:var(--card);border:1px solid var(--line);border-radius:20px;padding:24px;margin-top:24px}}
a{{color:var(--link)}}p{{max-width:72ch}}.wide{{display:block;max-width:100%;height:auto;border-radius:12px;margin:12px 0}}
.px{{image-rendering:pixelated}}.grid{{display:grid;grid-template-columns:repeat(auto-fill,minmax(168px,1fr));gap:12px;margin:12px 0}}
figure{{margin:0;border:1px solid var(--line);border-radius:14px;padding:12px;text-align:center}}figure img{{max-width:100%}}
figure picture img{{width:176px;height:176px;border-radius:8px}}.mark{{height:104px;width:100%;object-fit:contain}}
figcaption{{font-size:13px;color:#7c7c86;margin-top:6px}}.scroll{{overflow-x:auto}}table{{border-collapse:collapse;width:100%;font-size:14px}}
th,td{{text-align:left;vertical-align:top;padding:8px 10px;border-bottom:1px solid var(--line)}}
.tag{{font:600 11px 'IBM Plex Sans',system-ui;border:1px solid currentColor;border-radius:99px;padding:3px 9px;vertical-align:middle;white-space:nowrap;color:var(--mute)}}
.tag.ok,.tag.pick{{color:var(--link)}}.warn{{border-left:4px solid #c98400;padding:8px 14px}}
.two{{display:grid;grid-template-columns:1fr 1fr;gap:12px}}.theme{{border:1px solid var(--line);border-radius:14px;padding:14px}}
.demo{{display:flex;gap:12px;align-items:center;border-radius:12px;padding:10px;margin:10px 0}}.btn{{display:inline-block;border-radius:99px;padding:4px 14px;margin-top:6px;font-weight:600}}
.sw{{display:grid;grid-template-columns:28px 1fr 76px 52px;gap:8px;align-items:center;font-size:12px;margin-top:6px}}.sw i{{height:20px;border-radius:5px;border:1px solid #8886}}
.type{{border-bottom:1px solid var(--line);padding:8px 0}}.type span{{font-size:12px;color:var(--mute)}}
@media (max-width:720px){{.two{{grid-template-columns:1fr}}section{{padding:16px}}}}
</style></head><body><main>
<h1>Pixel Cat Guidelines</h1>
<p>Brand identity for the project referred to as P.A. The product is not named. <b>Approved:</b> the cat and
its ten poses. <b>Proposed, awaiting your decision:</b> logo use, colour, type, voice and motion.</p>
{body}</main></body></html>"""
    OUT.write_text(page, encoding="utf-8")
    print(OUT, f"{OUT.stat().st_size / 1e6:.2f} MB")


if __name__ == "__main__":
    main()
