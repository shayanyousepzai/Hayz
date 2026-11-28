"""Silhouette cat in ten app poses. Run: python poses.py

Style follows a reference picture the user supplied: solid black body, white
slit eyes, upright tail, no outline. Rows are typed by hand as (x0, x1) spans on
a 40 x 40 canvas. One head part is reused so the character stays consistent.
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

HERE = Path(__file__).resolve().parent
SIZE = 40
# "#" cat, "o" cat detail, "x" status mark, "g" muted mark
PAL = {"#": "#0A0A0B", "o": "#FFFFFF", "x": "#0A0A0B", "g": "#9A9AA2"}
DARK = {**PAL, "x": "#E8E8EC"}


def blank():
    return [["."] * SIZE for _ in range(SIZE)]


def fill(g, rows, ox=0, oy=0, ch="#"):
    """rows: {y: [(x0, x1), ...]} inclusive spans, shifted by (ox, oy)."""
    for y, spans in rows.items():
        for x0, x1 in spans:
            for x in range(x0 + ox, x1 + ox + 1):
                if 0 <= x < SIZE and 0 <= y + oy < SIZE:
                    g[y + oy][x] = ch


def dots(g, points, ch="x"):
    for x, y in points:
        g[y][x] = ch


def glyph(g, art, x, y, ch="x"):
    for j, line in enumerate(art):
        for i, c in enumerate(line):
            if c == "X":
                g[y + j][x + i] = ch


def rect(g, x0, y0, x1, y1, ch="#"):
    fill(g, {y: [(x0, x1)] for y in range(y0, y1 + 1)}, ch=ch)


# ------------------------------------------------------------------ the cat
STAND = {   # the reference pose, 29 wide x 32 tall
    0: [(6, 8)], 1: [(6, 8)], 2: [(6, 9)], 3: [(6, 9), (14, 16)],
    4: [(6, 9), (13, 17), (23, 25)], 5: [(6, 9), (13, 17), (22, 25)],
    **{y: [(6, 10), (12, 25)] for y in range(6, 10)},
    10: [(6, 25)], 11: [(5, 26)], 12: [(4, 26)], 13: [(4, 26)],
    14: [(3, 26)], 15: [(3, 26)], 16: [(2, 26)], 17: [(2, 26)],
    18: [(2, 25)], 19: [(2, 24)], 20: [(1, 25)], 21: [(1, 25)], 22: [(1, 26)],
    23: [(0, 5), (7, 26)], 24: [(0, 4), (9, 27)],
    25: [(0, 4), (10, 18), (22, 27)], 26: [(0, 3), (10, 15), (23, 28)],
    27: [(0, 3), (10, 15), (24, 28)], 28: [(1, 2), (10, 14), (26, 27)],
    29: [(10, 14)], 30: [(10, 14)], 31: [(11, 13)],
}

HEAD = {    # 15 wide; ears are added separately so they can move
    3: [(0, 13)], 4: [(0, 13)], 5: [(0, 13)], 6: [(0, 13)], 7: [(0, 13)],
    **{y: [(0, 14)] for y in range(8, 14)},
    14: [(1, 13)], 15: [(2, 12)], 16: [(3, 11)],
}
EARS = {
    "normal": {0: [(2, 4)], 1: [(1, 5), (11, 13)], 2: [(1, 5), (10, 13)]},
}


def head(g, x, y, ears="normal"):
    fill(g, EARS[ears], x, y)
    fill(g, HEAD, x, y)


def eyes(g, x, y, style="slit"):
    """x, y is the head origin."""
    lx, rx, top = x + 6, x + 11, y + 8
    for ex, side in ((lx, 0), (rx, 1)):
        if style == "slit":
            rect(g, ex, top, ex, top + 2, "o")
        elif style == "wide":
            rect(g, ex, top, ex + 1, top + 2, "o")
        elif style == "big":
            rect(g, ex - 1, top - 1, ex + 1, top + 3, "o")
            rect(g, ex, top + 1, ex, top + 2, "#")
        elif style == "up":
            rect(g, ex + 1, top - 2, ex + 1, top - 1, "o")
        elif style == "happy":
            dots(g, [(ex - 1, top + 2), (ex, top + 1), (ex + 1, top + 2)], "o")
        elif style == "closed":
            rect(g, ex - 1, top + 2, ex + 1, top + 2, "o")
        elif style == "focus":
            rect(g, ex - 1, top + 1, ex + 1, top + 1, "o")
        elif style == "confused":
            if side == 0:
                rect(g, ex - 1, top - 1, ex + 1, top + 2, "o")
            else:
                rect(g, ex, top + 1, ex, top + 2, "o")


def standing(ox=3, oy=5, eye="slit", tall_ears=False):
    g = blank()
    fill(g, STAND, ox, oy)
    if tall_ears:
        fill(g, {1: [(15, 15)], 2: [(14, 16), (25, 25)], 3: [(13, 17), (23, 25)]}, ox, oy)
    eyes(g, ox + 12, oy + 3, eye)
    return g


def sitting(eye="slit", ears="normal", tail="up", hx=14, hy=7):
    g = blank()
    fill(g, {
        20: [(15, 26)], 21: [(15, 26)], 22: [(14, 27)], 23: [(13, 27)],
        24: [(13, 27)], 25: [(12, 28)], 26: [(11, 28)], 27: [(11, 28)],
        28: [(10, 28)], 29: [(10, 28)], 30: [(10, 28)],
        31: [(9, 18), (20, 23), (25, 28)], 32: [(9, 18), (20, 23), (25, 28)],
        33: [(9, 18), (20, 23), (25, 28)], 34: [(10, 18), (20, 23), (25, 29)],
        35: [(11, 17), (20, 23), (26, 29)],
    })
    if tail == "up":
        fill(g, {
            16: [(4, 5)], 17: [(4, 6)], **{y: [(4, 7)] for y in range(18, 29)},
            29: [(5, 10)], 30: [(5, 10)], 31: [(6, 9)], 32: [(7, 9)],
        })
    else:   # resting on the floor
        fill(g, {32: [(2, 4)], 33: [(1, 9)], 34: [(1, 10)], 35: [(2, 11)]})
    head(g, hx, hy, ears)
    eyes(g, hx, hy, eye)
    return g


# ------------------------------------------------------------------ ten poses
def idle():
    return standing()


def listening():
    g = standing(eye="wide", tall_ears=True)
    dots(g, [(34, 13), (33, 14), (33, 15), (33, 16), (34, 17)])
    dots(g, [(38, 10), (37, 11), (36, 12), (36, 13), (36, 14), (36, 15),
             (36, 16), (36, 17), (36, 18), (37, 19), (38, 20)])
    return g


def thinking():
    g = sitting(eye="up", hx=13)
    rect(g, 30, 6, 31, 7, "x")
    rect(g, 33, 3, 35, 5, "x")
    rect(g, 36, 0, 38, 2, "x")
    return g


def speaking():
    g = standing(eye="slit")
    fill(g, {20: [(22, 27)], 21: [(23, 26)], 22: [(24, 25)]}, ch="o")
    for pts in ([(33, 17), (34, 16), (35, 15), (36, 14)],
                [(34, 21), (35, 21), (36, 21), (37, 21), (38, 21)],
                [(33, 25), (34, 26), (35, 27), (36, 28)]):
        dots(g, pts)
    return g


def success():
    g = blank()
    fill(g, {   # leaping body, climbing toward the head
        15: [(24, 31)], 16: [(22, 32)], 17: [(20, 32)], 18: [(17, 31)],
        19: [(14, 31)], 20: [(12, 33)], 21: [(10, 35)],
        22: [(9, 28), (31, 37)], 23: [(8, 27), (33, 37)], 24: [(7, 28)],
        25: [(7, 18), (26, 30)], 26: [(5, 15), (27, 30)],
        27: [(4, 8), (12, 15)], 28: [(3, 6), (11, 14)],
        29: [(2, 5), (11, 13)], 30: [(2, 4)],
    })
    fill(g, {
        9: [(4, 5)], 10: [(4, 6)], **{y: [(4, 7)] for y in range(11, 21)},
        21: [(5, 9)], 22: [(5, 9)], 23: [(6, 9)],
    })
    head(g, 21, 3)
    eyes(g, 21, 3, "happy")
    spark = ["..X..", "..X..", "XX.XX", "..X..", "..X.."]
    glyph(g, spark, 12, 6)
    glyph(g, [".X.", "X.X", ".X."], 37, 1)
    glyph(g, [".X.", "X.X", ".X."], 17, 0)
    rect(g, 6, 35, 14, 35, "g")
    rect(g, 20, 35, 30, 35, "g")
    return g


def tilted_head(g, x, y):
    """The normal head, sheared by whole pixels so it cocks to one side."""
    flat = blank()
    head(flat, x, y)
    for col in range(SIZE):
        drop = (col - x) // 4 - 2
        for row in range(SIZE):
            if flat[row][col] == "#" and 0 <= row + drop < SIZE:
                g[row + drop][col] = "#"


def error():
    g = blank()
    fill(g, {   # slumped sit with splayed paws, tail curled like a question mark
        22: [(11, 20)], 23: [(11, 21)], 24: [(10, 22)], 25: [(9, 23)],
        26: [(8, 23)], 27: [(7, 24)], 28: [(6, 24)], 29: [(5, 24)],
        30: [(4, 24)], 31: [(4, 24)],
        32: [(3, 10), (13, 17), (20, 24)], 33: [(2, 10), (13, 17), (20, 25)],
        34: [(2, 9), (13, 17), (21, 26)], 35: [(2, 7), (14, 16), (23, 26)],
    })
    fill(g, {
        10: [(30, 35)], 11: [(29, 36)], 12: [(28, 31), (34, 37)],
        13: [(28, 30), (35, 37)], 14: [(35, 37)], 15: [(35, 37)],
        16: [(34, 37)], 17: [(33, 36)], 18: [(32, 35)],
        **{y: [(31, 33)] for y in range(19, 28)},
        28: [(30, 33)], 29: [(29, 33)], 30: [(27, 32)], 31: [(25, 31)],
        32: [(25, 29)],
    })
    tilted_head(g, 9, 8)
    rect(g, 15, 15, 15, 17, "o")        # one slit higher than the other
    rect(g, 20, 17, 20, 19, "o")
    return g


def sleeping():
    g = blank()
    fill(g, {   # loaf
        23: [(12, 19)], 24: [(9, 22)], 25: [(7, 24)], 26: [(6, 25)],
        **{y: [(5, 25)] for y in range(27, 33)},
        33: [(5, 31)], 34: [(6, 33)], 35: [(8, 31)],
    })
    head(g, 21, 19)
    eyes(g, 21, 19, "closed")
    rect(g, 11, 31, 22, 31, "o")        # line that separates the curled tail
    dots(g, [(10, 32), (23, 30)], "o")
    glyph(g, ["XXX", ".X.", "XXX"], 27, 15)
    glyph(g, ["XXXX", "..X.", ".X..", "XXXX"], 31, 9)
    glyph(g, ["XXXXX", "...X.", "..X..", ".X...", "XXXXX"], 34, 2)
    return g


def excited():
    g = standing(ox=3, oy=2, eye="big", tall_ears=True)
    mark = ["XX", "XX", "XX", "XX", "XX", "..", "XX", "XX"]
    glyph(g, mark, 33, 2)
    glyph(g, mark, 37, 4)
    rect(g, 4, 36, 7, 36, "g")
    rect(g, 13, 38, 18, 38, "g")
    rect(g, 26, 36, 31, 36, "g")
    return g


def working():
    g = sitting(eye="focus", hx=13)
    rect(g, 20, 24, 38, 35, "o")        # white gap around the laptop
    rect(g, 21, 25, 37, 33)
    rect(g, 28, 28, 30, 30, "o")        # mark on the lid
    rect(g, 18, 35, 39, 36)
    rect(g, 21, 34, 37, 34, "o")
    return g


def offline():
    """Back turned to you, beside empty signal bars and a cross."""
    g = blank()
    head(g, 7, 9)
    fill(g, {
        25: [(8, 20)], 26: [(7, 21)], 27: [(6, 22)],
        **{y: [(5, 23)] for y in range(28, 34)},
        34: [(6, 23)], 35: [(8, 22)],
    })
    fill(g, {
        27: [(31, 32)], 28: [(30, 33)], 29: [(30, 33)], 30: [(30, 33)],
        31: [(29, 33)], 32: [(23, 33)], 33: [(23, 32)], 34: [(23, 31)],
        35: [(23, 29)],
    })
    rect(g, 15, 32, 24, 32, "o")        # separates the wrapped tail
    dots(g, [(13, 31), (14, 31)], "o")
    rect(g, 26, 14, 28, 16, "g")
    rect(g, 31, 10, 33, 16, "g")
    rect(g, 36, 6, 38, 16, "g")
    for i in range(7):                  # solid cross, two pixels thick
        dots(g, [(24 + i, 1 + i), (25 + i, 1 + i), (30 - i, 1 + i), (31 - i, 1 + i)])
    return g


POSES = [
    ("Idle", idle), ("Listening", listening), ("Thinking", thinking),
    ("Speaking", speaking), ("Success", success), ("Error", error),
    ("Sleeping", sleeping), ("Excited", excited), ("Working", working),
    ("Offline", offline),
]


def image(grid, pal=PAL, rim=None):
    im = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    px = lambda h: tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,)
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            if ch != ".":
                im.putpixel((x, y), px(pal[ch]))
            elif rim and any(
                0 <= x + dx < SIZE and 0 <= y + dy < SIZE and grid[y + dy][x + dx] == "#"
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))
            ):
                im.putpixel((x, y), px(rim))
    return im


def font(size):
    try:
        return ImageFont.truetype("segoeui.ttf", size)
    except OSError:
        return ImageFont.load_default(size)


def sheet(path, bg, tile, ink, rim=None):
    k, cell, gap = 8, 360, 18
    im = Image.new("RGB", (5 * cell + 6 * gap, 2 * (cell + 40) + 3 * gap), bg)
    d = ImageDraw.Draw(im)
    for i, (name, fn) in enumerate(POSES):
        x = gap + (i % 5) * (cell + gap)
        y = gap + (i // 5) * (cell + 40 + gap)
        d.rounded_rectangle((x, y, x + cell - 1, y + cell + 39), 26, fill=tile)
        big = image(fn(), DARK if rim else PAL, rim).resize((SIZE * k, SIZE * k), Image.NEAREST)
        im.paste(big, (x + 20, y + 20), big)
        d.text((x + cell // 2, y + cell + 12), f"{i + 1}. {name}", font=font(24), fill=ink, anchor="mm")
    im.save(path)


def small_sizes(path):
    """Every pose at true 1x (40 px) and 2x, to check the marks survive."""
    im = Image.new("RGB", (10 * 92 + 12, 150), "#F7F7F7")
    for i, (_, fn) in enumerate(POSES):
        one = image(fn())
        two = one.resize((80, 80), Image.NEAREST)
        im.paste(one, (32 + i * 92, 10), one)
        im.paste(two, (12 + i * 92, 60), two)
    im.save(path)


def main():
    out = HERE / "sprites"
    out.mkdir(exist_ok=True)
    for i, (name, fn) in enumerate(POSES, 1):
        stem = f"{i:02d}-{name.lower()}"
        image(fn()).save(out / f"{stem}-40px.png")
        image(fn()).resize((400, 400), Image.NEAREST).save(out / f"{stem}-400px.png")
        image(fn(), DARK, "#E8E8EC").save(out / f"{stem}-dark-40px.png")
    small_sizes(HERE / "poses-small.png")
    sheet(HERE / "poses-light.png", "#E9E9EA", "#F7F7F7", "#17171A")
    sheet(HERE / "poses-dark.png", "#101013", "#1D1D22", "#F1F1F3", rim="#E8E8EC")
    print(f"{len(POSES)} poses written to {HERE}")


if __name__ == "__main__":
    main()
