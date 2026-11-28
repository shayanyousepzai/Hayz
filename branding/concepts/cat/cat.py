"""Light grey chibi cat sketch. Run: python cat.py

One cat, several faces, optional headphones. Same hand-placed pixel method as
../source/sprites.py. The body is drawn as a left half and mirrored; eyes, tail
and light are not.
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / "source"))
from sprites import blank, outline, paint, span  # noqa: E402

FACES = ("neutral", "happy", "cool", "thinking", "blink")

PAL = {
    "K": "#2B2E3D",  # ink
    "G": "#D3D7E0",  # light grey fur
    "D": "#ABB1C1",  # fur shade
    "L": "#EEF0F5",  # fur light
    "S": "#8A91A6",  # stripes and whiskers
    "W": "#FFFFFF",
    "P": "#FF9CB0",  # nose, inner ear, blush
    "A": "#4FD6E8",  # ice-cyan accent
    "a": "#2796B5",
    "H": "#7A83A8",  # headphones (accessory only)
    "h": "#555D82",
}


def mirrored(grid, rows):
    """rows: {y: (x0, x1)} on the left half; fills both halves."""
    n = len(grid)
    for y, (x0, x1) in rows.items():
        span(grid, y, x0, x1, "G")
        span(grid, y, n - 1 - x1, n - 1 - x0, "G")


def both(grid, y, x, chars):
    paint(grid, {y: [(x, chars), (len(grid) - x - len(chars), chars[::-1])]})


def eyes(grid, rows):
    """Paint the same eye twice, unmirrored, so both highlights sit the same side."""
    for x in (7, 20):
        paint(grid, {y: [(x, chars)] for y, chars in rows.items()})


def cat(face="neutral", headphones=False):
    g = blank(32)
    mirrored(g, {
        # ears
        2: (7, 7), 3: (6, 8), 4: (6, 9), 5: (6, 10), 6: (6, 11),
        # head
        7: (6, 15), 8: (5, 15), 9: (5, 15), 10: (4, 15), 11: (4, 15),
        12: (4, 15), 13: (4, 15), 14: (4, 15), 15: (4, 15), 16: (4, 15),
        17: (5, 15), 18: (6, 15), 19: (8, 15),
        # sitting body
        20: (10, 15), 21: (9, 15), 22: (9, 15), 23: (8, 15), 24: (8, 15),
        25: (8, 15), 26: (8, 15), 27: (9, 15),
    })
    both(g, 4, 7, "P")
    both(g, 5, 7, "PP")
    both(g, 6, 8, "PP")
    # tail curling up on the right
    paint(g, {
        19: [(27, "SS")], 20: [(27, "SSS")], 21: [(27, "GGG")],
        22: [(27, "SSS")], 23: [(27, "GGG")], 24: [(26, "GGGG")],
        25: [(24, "GGGGG")], 26: [(24, "GGGG")], 27: [(23, "DDD")],
    })
    # light, shade, tabby marks
    paint(g, {8: [(8, "LLLL")], 9: [(7, "LL")], 10: [(6, "L")], 11: [(6, "L")]})
    both(g, 7, 12, "S..S")
    both(g, 8, 15, "S")
    both(g, 8, 13, "S")
    both(g, 9, 15, "S")
    both(g, 13, 4, "SS")
    both(g, 15, 4, "SS")
    both(g, 18, 7, "DDD")
    both(g, 19, 9, "DDDDDDD")
    # muzzle, chest, paws
    both(g, 15, 13, "WW")
    both(g, 16, 12, "WWWW")
    both(g, 17, 12, "WWWW")
    both(g, 18, 13, "WWW")
    both(g, 22, 13, "WWW")
    both(g, 23, 13, "WWW")
    both(g, 24, 14, "WW")
    for y in (23, 24, 25, 26, 27):
        both(g, y, 11, "D")
    both(g, 26, 15, "D")
    both(g, 27, 15, "D")
    both(g, 26, 12, "WWW")
    both(g, 27, 12, "WWW")
    # collar and tag, nose, blush
    both(g, 20, 10, "AAAAAA")
    both(g, 21, 15, "A")
    both(g, 22, 15, "a")
    both(g, 15, 15, "P")
    both(g, 17, 6, "PPP")

    smile = {16: [(14, "K..K")], 17: [(15, "KK")]}
    if face == "neutral":
        eyes(g, {10: ".KKK.", 11: "KWWKK", 12: "KWWKK", 13: "KKKKK",
                 14: "KaAWK", 15: ".KKK."})
        paint(g, smile)
    elif face == "blink":
        eyes(g, {13: "K...K", 14: ".KKK."})
        paint(g, smile)
    elif face == "happy":
        eyes(g, {12: ".KKK.", 13: "K...K"})
        paint(g, {16: [(13, "KKKKKK")], 17: [(14, "KPPK")], 18: [(15, "KK")]})
    elif face == "cool":   # half lids and a one-sided smirk
        eyes(g, {12: "KKKKK", 13: "KWWKK", 14: "KaAWK", 15: ".KKK."})
        paint(g, {16: [(17, "K")], 17: [(14, "KKK")]})
    elif face == "thinking":
        eyes(g, {10: ".KKK.", 11: "KKWWK", 12: "KKWWK", 13: "KKKKK",
                 14: "KaaaK", 15: ".KKK."})
        paint(g, {17: [(15, "KK")]})

    if headphones:
        both(g, 6, 12, "HHHH")
        both(g, 7, 10, "HHhhhh")
        both(g, 8, 8, "HH")
        both(g, 9, 6, "HH")
        both(g, 10, 4, "HH")
        for y in range(11, 17):
            both(g, y, 2, "HHhh")
        both(g, 12, 3, "A")
        both(g, 13, 3, "A")
        both(g, 14, 3, "a")

    outline(g)
    if not headphones:
        both(g, 14, 1, "SSS")
    both(g, 17, 2, "SSS")
    if face == "thinking":
        paint(g, {0: [(25, "AA")], 1: [(25, "AA")], 3: [(28, "A")]})
    return g


def image(grid):
    n = len(grid)
    im = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            if ch != ".":
                c = PAL[ch]
                im.putpixel((x, y), tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) + (255,))
    return im


def stamp(canvas, im, x, y, k):
    big = im.resize((im.width * k, im.height * k), Image.NEAREST)
    canvas.paste(big, (x, y), big)


def font(size):
    try:
        return ImageFont.truetype("segoeui.ttf", size)
    except OSError:
        return ImageFont.load_default(size)


def main():
    out = HERE / "sprites"
    out.mkdir(exist_ok=True)
    pale, paper, night, dim = "#F2F3F7", "#F4F2EE", "#161821", "#20222C"

    sheet = Image.new("RGB", (1200, 1360), night)
    d = ImageDraw.Draw(sheet)
    d.rectangle((0, 560, 1200, 1120), fill=paper)
    looks = (("A  Cute", "neutral", False), ("B  Cool, with headphones", "cool", True))
    for i, (label, face, phones) in enumerate(looks):
        im = image(cat(face, phones))
        for top, colour in ((0, pale), (560, dim)):
            stamp(sheet, im, 44 + i * 600, top + 14, 16)
            d.text((300 + i * 600, top + 530), label, font=font(28), fill=colour, anchor="mm")
    for i, face in enumerate(FACES):
        stamp(sheet, image(cat(face)), 24 + i * 238, 1134, 6)
        d.text((120 + i * 238, 1338), face, font=font(20), fill=pale, anchor="mm")
    sheet.save(HERE / "cat.png")

    for phones in (False, True):
        for face in FACES:
            name = f"cat-{face}{'-headphones' if phones else ''}-32px.png"
            image(cat(face, phones)).save(out / name)
        used = {c for r in cat("neutral", phones) for c in r if c != "."}
        print(f"headphones={phones}: {len(used)} colours")


if __name__ == "__main__":
    main()
