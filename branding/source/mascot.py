"""Character sheet, state animations and sprite sheets. Run: python mascot.py

poses.py holds the approved drawings. This module only recomposes them and adds
the front and side views. Layers: "#" cat, "o" eyes and detail, "x" status
mark, "g" muted mark.
"""
import json
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

import poses as P

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "mascot"
N = P.SIZE          # drawing canvas
PAD = 2             # padding so the dark-theme rim is never clipped
F = N + PAD * 2     # exported frame size
GROUND = 36         # lowest cat row of every grounded frame

INK, WHITE, PALE, MUTED = "#0A0A0B", "#FFFFFF", "#E8E8EC", "#85858F"
THEMES = {
    "light": {"#": INK, "o": WHITE, "x": INK, "g": MUTED, "r": None,
              "bg": "#F6F6F6"},
    "dark": {"#": INK, "o": WHITE, "x": PALE, "g": MUTED, "r": PALE,
             "bg": "#101013"},
}


# ---------------------------------------------------------------- grid helpers
def copy(g):
    return [row[:] for row in g]


def only(g, keys):
    return [[c if c in keys else "." for c in row] for row in g]


def drop_marks(g, keys="xg", where=lambda x, y: True):
    return [["." if c in keys and where(x, y) else c for x, c in enumerate(row)]
            for y, row in enumerate(g)]


def shift(g, dy, keys="#oxg"):
    """Move the chosen layers vertically; refuses to push pixels off canvas."""
    out = [["." if c in keys else c for c in row] for row in g]
    for y, row in enumerate(g):
        for x, c in enumerate(row):
            if c in keys and c != ".":
                assert 0 <= y + dy < N, f"pixel {x},{y} leaves the canvas"
                out[y + dy][x] = c
    return out


def bottom(g):
    return max(y for y, row in enumerate(g) if "#" in row)


def ground(g):
    return shift(g, GROUND - bottom(g))


def breathe(g, split):
    """Everything above `split` sinks one pixel; the feet never move."""
    out = [[c if (y >= split or c in "xg") else "." for c in row]
           for y, row in enumerate(g)]
    for y in range(split):
        for x, c in enumerate(g[y]):
            if c in "#o":
                out[y + 1][x] = c
    return out


def bold(g, points, dx=1, dy=0):
    for x, y in points:
        for px, py in ((x, y), (x + dx, y + dy)):
            g[py][px] = "x"
    return g


# ------------------------------------------------------------------ new views
def front():
    g = P.blank()
    P.fill(g, {
        6: [(14, 16), (23, 25)], 7: [(13, 17), (22, 26)], 8: [(13, 17), (22, 26)],
        **{y: [(12, 27)] for y in range(9, 20)},
        20: [(13, 26)], 21: [(14, 25)], 22: [(15, 24)], 23: [(14, 25)],
        24: [(14, 25)], 25: [(13, 26)], 26: [(12, 27)], 27: [(12, 27)],
        28: [(11, 28)], 29: [(11, 28)], 30: [(11, 17), (22, 28)],
        31: [(11, 17), (22, 28)], 32: [(10, 17), (22, 28)],
        33: [(10, 17), (22, 34)], 34: [(10, 17), (22, 34)],
        35: [(11, 17), (22, 33)], 36: [(11, 17), (22, 28)],
    })
    P.fill(g, {24: [(33, 34)], **{y: [(32, 34)] for y in range(25, 33)}})
    P.rect(g, 16, 14, 16, 16, "o")
    P.rect(g, 23, 14, 23, 16, "o")
    return g


def side():
    g = P.blank()
    P.fill(g, {
        9: [(23, 25), (31, 32)], 10: [(23, 26), (30, 33)],
        11: [(23, 27), (29, 33)], 12: [(22, 33)], 13: [(21, 34)],
        **{y: [(21, 35)] for y in range(14, 18)},
        18: [(21, 36)], 19: [(20, 36)], 20: [(19, 34)], 21: [(12, 33)],
        22: [(9, 32)], 23: [(8, 31)], 24: [(7, 31)],
        **{y: [(7, 31)] for y in range(25, 29)},
        29: [(8, 32)],
        **{y: [(8, 10), (15, 17), (23, 25), (30, 32)] for y in range(30, 35)},
        35: [(8, 11), (15, 18), (23, 26), (30, 34)],
        36: [(8, 11), (15, 18), (23, 26), (30, 34)],
    })
    P.fill(g, {
        7: [(4, 5)], 8: [(4, 6)], **{y: [(4, 7)] for y in range(9, 22)},
        22: [(5, 8)], 23: [(5, 8)],
    })
    P.rect(g, 31, 15, 31, 17, "o")
    return g


def back():
    return ground(drop_marks(P.offline()))


# --------------------------------------------------------------------- states
def idle_frames():
    base = ground(P.standing())
    blink = ground(P.standing(eye="closed"))
    flick = copy(base)
    for y in range(0, 9):       # tail tip leans one pixel
        for x in range(7, 15):
            flick[y][x] = base[y][x + 1] if x < 13 else "."
    return [(base, 900), (breathe(base, 30), 700), (base, 900), (blink, 120),
            (flick, 400)]


def listening_frames():
    base = ground(drop_marks(P.standing(eye="wide", tall_ears=True)))
    inner = bold(copy(base), [(33, 14), (32, 15), (32, 16), (32, 17), (33, 18)])
    outer = bold(copy(inner), [(38, 11), (37, 12), (36, 13), (36, 14), (36, 15),
                               (36, 16), (36, 17), (36, 18), (36, 19), (37, 20),
                               (38, 21)])
    return [(base, 180), (inner, 180), (outer, 260)]


def thinking_frames():
    full = ground(P.thinking())
    return [
        (drop_marks(full, where=lambda x, y: x >= 33), 300),
        (drop_marks(full, where=lambda x, y: x >= 36), 300),
        (full, 450),
    ]


def speaking_frames():
    shut = ground(drop_marks(P.standing()))
    small = copy(shut)
    top = 20 + GROUND - bottom(P.standing())
    P.fill(small, {top: [(23, 26)]}, ch="o")
    wide = ground(drop_marks(P.speaking()))

    def lines(g):
        g = copy(g)
        bold(g, [(33, 18), (34, 17), (35, 16), (36, 15)])
        bold(g, [(34, 22), (35, 22), (36, 22), (37, 22), (38, 22)], 0, 1)
        return bold(g, [(33, 26), (34, 27), (35, 28), (36, 29)])

    return [(shut, 130), (small, 130), (lines(wide), 160), (small, 130)]


PLUS = ["..XX..", "..XX..", "XXXXXX", "XXXXXX", "..XX..", "..XX.."]
DOT = ["XX", "XX"]


def sparkle(g, plus=(10, 3), dots=((37, 2), (18, 0))):
    g = copy(g)
    P.glyph(g, PLUS, *plus)
    for at in dots:
        P.glyph(g, DOT, *at)
    return g


def success_frames():
    stand = ground(P.standing(eye="happy"))
    crouch = breathe(stand, 30)
    leap = drop_marks(P.success())
    ground_dashes = only(P.success(), "g")
    high = shift(leap, -2, "#o")
    for y in range(N):
        for x in range(N):
            if ground_dashes[y][x] == "g":
                leap[y][x] = high[y][x] = "g"
    return [(crouch, 140), (leap, 140), (sparkle(high), 260), (sparkle(stand, (1, 9), ((36, 8), (23, 1))), 600)]


def error_frames():
    tilted = ground(P.error())
    upright = copy(tilted)
    for y in range(0, 26):      # swap the cocked head for a level one
        for x in range(0, 25):
            upright[y][x] = "."
    P.head(upright, 9, 8 + GROUND - bottom(P.error()))
    P.fill(upright, {23: [(11, 21)], 24: [(10, 22)], 25: [(9, 23)]})
    dy = 8 + GROUND - bottom(P.error())
    P.eyes(upright, 9, dy)
    blink = [["#" if c == "o" else c for c in row] for row in tilted]
    P.rect(blink, 14, 18, 16, 18, "o")
    P.rect(blink, 19, 20, 21, 20, "o")
    return [(upright, 250), (tilted, 900), (blink, 120), (tilted, 900)]


def sleeping_frames():
    full = ground(P.sleeping())
    one = drop_marks(full, where=lambda x, y: y < 14)
    two = drop_marks(full, where=lambda x, y: y < 8)
    return [(one, 600), (two, 600), (full, 600), (breathe(full, 31), 800)]


def excited_frames():
    low = ground(drop_marks(P.standing(eye="big", tall_ears=True), "x"))
    high = P.excited()
    marked = copy(low)
    for y, row in enumerate(high):
        for x, c in enumerate(row):
            if c == "x":
                marked[y][x] = "x"
    return [(low, 160), (high, 220), (marked, 160), (high, 220)]


def working_frames():
    base = ground(P.working())
    dim = copy(base)
    dy = GROUND - bottom(P.working())
    P.rect(dim, 29, 29 + dy, 29, 29 + dy, "#")
    blink = [row[:] for row in base]
    for y in range(0, 21):
        for x in range(N):
            if blink[y][x] == "o":
                blink[y][x] = "#"
    return [(base, 500), (dim, 300), (base, 500), (blink, 120)]


def offline_frames():
    base = ground(P.offline())
    flick = copy(base)
    dy = GROUND - bottom(P.offline())
    for x in (31, 32):          # tail tip lowers one pixel
        flick[27 + dy][x] = "."
    no_cross = drop_marks(base, "x")
    return [(base, 1200), (flick, 700), (no_cross, 300)]


STATES = {
    "idle": (idle_frames, True, True),
    "listening": (listening_frames, True, True),
    "thinking": (thinking_frames, True, True),
    "speaking": (speaking_frames, True, True),
    "success": (success_frames, False, False),
    "error": (error_frames, False, True),
    "sleeping": (sleeping_frames, True, True),
    "excited": (excited_frames, False, False),
    "working": (working_frames, True, True),
    "offline": (offline_frames, True, True),
}   # name: (builder, loops, feet stay on the ground)


# ------------------------------------------------------------------ rendering
def rgba(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def padded(g):
    out = [["."] * F for _ in range(F)]
    for y, row in enumerate(g):
        out[y + PAD][PAD:PAD + N] = row
    return out


def rim_points(g):
    n = len(g)
    return [(x, y) for y in range(n) for x in range(n) if g[y][x] == "." and any(
        0 <= x + dx < n and 0 <= y + dy < n and g[y + dy][x + dx] == "#"
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))]


def render(g, theme):
    g = padded(g)
    t = THEMES[theme]
    im = Image.new("RGBA", (F, F), (0, 0, 0, 0))
    for y, row in enumerate(g):
        for x, c in enumerate(row):
            if c != ".":
                im.putpixel((x, y), rgba(t[c]))
    if t["r"]:
        for x, y in rim_points(g):
            im.putpixel((x, y), rgba(t["r"]))
    return im


def layer(g, keys):
    """White alpha mask, ready to be tinted by the app."""
    g = padded(g)
    im = Image.new("RGBA", (F, F), (0, 0, 0, 0))
    points = rim_points(g) if keys == "r" else [
        (x, y) for y in range(F) for x in range(F) if g[y][x] in keys]
    for p in points:
        im.putpixel(p, (255, 255, 255, 255))
    return im


def strip(images):
    out = Image.new("RGBA", (F * len(images), F), (0, 0, 0, 0))
    for i, im in enumerate(images):
        out.paste(im, (i * F, 0))
    return out


def on_bg(im, bg, k):
    base = Image.new("RGBA", im.size, rgba(bg))
    base.alpha_composite(im)
    return base.resize((im.width * k, im.height * k), Image.NEAREST).convert("RGB")


def font(size):
    try:
        return ImageFont.truetype("segoeui.ttf", size)    # review sheets only
    except OSError:
        return ImageFont.load_default(size)


def build_states():
    contact_rows = []
    for name, (fn, loop, grounded) in STATES.items():
        frames = fn()
        grids = [g for g, _ in frames]
        if grounded:
            lows = {bottom(g) for g in grids}
            assert lows == {GROUND}, f"{name}: feet move {lows}"
        d = OUT / name
        d.mkdir(parents=True, exist_ok=True)
        for theme in THEMES:
            ims = [render(g, theme) for g in grids]
            strip(ims).save(d / f"sheet-{theme}.png")
            gifs = [on_bg(i, THEMES[theme]["bg"], 8) for i in ims]
            gifs[0].save(d / f"preview-{theme}.gif", save_all=True,
                         append_images=gifs[1:], loop=0, disposal=1,
                         duration=[ms for _, ms in frames], optimize=False)
        for label, keys in (("cat", "#"), ("detail", "o"), ("marks", "x"),
                            ("muted", "g"), ("rim", "r")):
            strip([layer(g, keys) for g in grids]).save(d / f"layer-{label}.png")
        (d / "animation.json").write_text(json.dumps({
            "state": name, "frameWidth": F, "frameHeight": F,
            "frames": len(frames), "durationsMs": [ms for _, ms in frames],
            "loop": loop, "restFrame": 0 if loop else len(frames) - 1,
            "sampling": "nearest",
        }, indent=2), encoding="utf-8")
        contact_rows.append((name, grids))

    widest = max(len(g) for _, g in contact_rows)
    for theme in THEMES:
        k, cell = 5, F * 5 + 10
        sheet = Image.new("RGB", (150 + widest * cell + 90, len(contact_rows) * cell),
                          THEMES[theme]["bg"])
        d = ImageDraw.Draw(sheet)
        ink = "#17171A" if theme == "light" else "#F1F1F3"
        for r, (name, grids) in enumerate(contact_rows):
            d.text((14, r * cell + cell // 2), name, font=font(22), fill=ink, anchor="lm")
            d.line((0, r * cell, sheet.width, r * cell), fill=MUTED)
            for i, g in enumerate(grids):
                im = on_bg(render(g, theme), THEMES[theme]["bg"], k)
                sheet.paste(im, (150 + i * cell, r * cell + 5))
            one = render(grids[0], theme)               # true 1x check
            sheet.paste(one, (150 + widest * cell + 20, r * cell + cell // 2 - 22), one)
        sheet.save(OUT / f"states-{theme}.png")


EXPRESSIONS = ("neutral", "happy", "curious", "thinking", "confused")


def expression(name):
    g = P.blank()
    if name == "curious":       # head level, eyes wide and glancing aside
        P.head(g, 12, 11)
        P.rect(g, 15, 17, 16, 20, "o")
        P.rect(g, 20, 17, 21, 20, "o")
    elif name == "confused":
        P.tilted_head(g, 12, 12)
        P.rect(g, 18, 19, 18, 21, "o")
        P.rect(g, 23, 21, 23, 23, "o")
        P.glyph(g, [".XXXX.", "XX..XX", "...XX.", "..XX..", "......",
                    "..XX.."], 31, 3)
    else:
        P.head(g, 12, 11)
        P.eyes(g, 12, 11, {"neutral": "slit", "happy": "happy", "thinking": "up"}[name])
        if name == "thinking":
            P.rect(g, 29, 8, 30, 9, "x")
            P.rect(g, 32, 4, 34, 6, "x")
    return g


def build_character_sheet():
    d = OUT / "character-sheet"
    d.mkdir(parents=True, exist_ok=True)
    views = [("front", front()), ("three-quarter", ground(P.standing())),
             ("side", side()), ("back", back())]
    faces = [(n, expression(n)) for n in EXPRESSIONS]
    for kind, items in (("view", views), ("expression", faces)):
        for name, g in items:
            for theme in THEMES:
                render(g, theme).save(d / f"{kind}-{name}-{theme}.png")
    for theme in THEMES:
        k, cell = 7, F * 7
        bg = THEMES[theme]["bg"]
        ink = "#17171A" if theme == "light" else "#F1F1F3"
        sheet = Image.new("RGB", (5 * cell + 40, 2 * (cell + 50) + 80), bg)
        draw = ImageDraw.Draw(sheet)
        for row, (title, items) in enumerate((("Views", views), ("Expressions", faces))):
            y = row * (cell + 90) + 10
            draw.text((20, y), title, font=font(30), fill=ink)
            offset = 20 + (5 - len(items)) * cell // 2
            for i, (name, g) in enumerate(items):
                sheet.paste(on_bg(render(g, theme), bg, k), (offset + i * cell, y + 40))
                draw.text((offset + i * cell + cell // 2, y + cell + 55), name,
                          font=font(22), fill=ink, anchor="mm")
        sheet.save(d / f"character-sheet-{theme}.png")


def pale(g):
    """Dark-mode alternative: the cat layer tinted pale, eyes showing through."""
    holes = padded([["." if c == "o" else c for c in row] for row in g])
    colours = {"#": "#F1F1F3", "x": PALE, "g": MUTED}
    im = Image.new("RGBA", (F, F), (0, 0, 0, 0))
    for y, row in enumerate(holes):
        for x, c in enumerate(row):
            if c != ".":
                im.putpixel((x, y), rgba(colours[c]))
    return im


def build_dark_options():
    grids = [ground(P.standing()), ground(P.thinking()), ground(P.sleeping()),
             ground(P.working())]
    k, cell = 5, F * 5
    bg = THEMES["dark"]["bg"]
    sheet = Image.new("RGB", (170 + len(grids) * cell, 2 * cell + 20), bg)
    d = ImageDraw.Draw(sheet)
    rows = (("Black cat,", "pale rim", lambda g: render(g, "dark")),
            ("Pale cat,", "dark eyes", pale))
    for r, (first, second, draw) in enumerate(rows):
        y = r * cell + 10
        for dy, text in ((-14, first), (14, second)):
            d.text((20, y + cell // 2 + dy), text, font=font(20), fill="#F1F1F3", anchor="lm")
        for i, g in enumerate(grids):
            sheet.paste(on_bg(draw(g), bg, k), (170 + i * cell, y))
    sheet.save(OUT / "dark-mode-options.png")


if __name__ == "__main__":
    build_character_sheet()
    build_dark_options()
    build_states()
    print("character sheet and", len(STATES), "states written to", OUT)
