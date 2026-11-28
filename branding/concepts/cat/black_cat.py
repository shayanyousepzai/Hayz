"""Black chibi cat sketch. Run: python black_cat.py

Same body as cat.py (the light grey version, kept for reference), redrawn for
dark fur: a lit rim instead of an ink outline, glowing eyes, pale mouth.
"""
from pathlib import Path

from PIL import Image, ImageDraw

from cat import FACES, both, eyes, font, mirrored, stamp
from sprites import blank, outline, paint  # path is set up by the cat import

HERE = Path(__file__).resolve().parent

PAL = {
    "R": "#787F9F",  # rim light around the silhouette
    "G": "#282934",  # black fur
    "D": "#181920",  # deepest shade
    "L": "#454759",  # fur light
    "M": "#363846",  # muzzle
    "K": "#0B0B10",  # pupils
    "W": "#FFFFFF",
    "T": "#D5D8E6",  # mouth
    "S": "#989DB5",  # whiskers
    "P": "#FF8FA8",  # nose, inner ear
    "p": "#8E4A66",  # blush
    "A": "#5FE3F2",  # ice-cyan eyes and collar
    "a": "#2796B5",
    "H": "#E4E7EF",  # headphones (accessory only)
    "h": "#A9AFC4",
}


def cat(face="neutral", headphones=False):
    g = blank(32)
    mirrored(g, {
        2: (7, 7), 3: (6, 8), 4: (6, 9), 5: (6, 10), 6: (6, 11),
        7: (6, 15), 8: (5, 15), 9: (5, 15), 10: (4, 15), 11: (4, 15),
        12: (4, 15), 13: (4, 15), 14: (4, 15), 15: (4, 15), 16: (4, 15),
        17: (5, 15), 18: (6, 15), 19: (8, 15),
        20: (10, 15), 21: (9, 15), 22: (9, 15), 23: (8, 15), 24: (8, 15),
        25: (8, 15), 26: (8, 15), 27: (9, 15),
    })
    both(g, 4, 7, "P")
    both(g, 5, 7, "PP")
    both(g, 6, 8, "PP")
    # tail curling up on the right
    paint(g, {
        19: [(27, "LL")], 20: [(27, "LGG")], 21: [(27, "GGG")],
        22: [(27, "GGG")], 23: [(27, "GGG")], 24: [(26, "GGGG")],
        25: [(24, "GGGGG")], 26: [(24, "GGGG")], 27: [(23, "DDD")],
    })
    # fur light and shade
    paint(g, {7: [(12, "LLL")], 8: [(8, "LLLL")], 9: [(7, "LL")],
              10: [(6, "L")], 11: [(6, "L")]})
    both(g, 18, 7, "DDD")
    both(g, 19, 9, "DDDDDDD")
    # muzzle, chest tuft, paws
    both(g, 15, 13, "MMM")
    both(g, 16, 12, "MMMM")
    both(g, 17, 12, "MMMM")
    both(g, 18, 13, "MMM")
    both(g, 23, 13, "LLL")
    both(g, 24, 14, "LL")
    for y in (23, 24, 25, 26, 27):
        both(g, y, 11, "D")
    both(g, 26, 15, "D")
    both(g, 27, 15, "D")
    both(g, 26, 12, "LLL")
    both(g, 27, 12, "LLL")
    # collar and tag, nose, blush
    both(g, 20, 10, "AAAAAA")
    both(g, 21, 15, "A")
    both(g, 22, 15, "a")
    both(g, 15, 15, "P")
    both(g, 17, 6, "ppp")

    smile = {16: [(14, "T..T")], 17: [(15, "TT")]}
    if face == "neutral":
        eyes(g, {10: ".AAA.", 11: "AWWKA", 12: "AWWKA", 13: "AKKKA",
                 14: "aAKAa", 15: ".aaa."})
        paint(g, smile)
    elif face == "blink":
        eyes(g, {13: "A...A", 14: ".AAA."})
        paint(g, smile)
    elif face == "happy":
        eyes(g, {11: ".AAA.", 12: "AAAAA", 13: "A...A"})
        paint(g, {16: [(13, "TTTTTT")], 17: [(14, "TPPT")], 18: [(15, "TT")]})
    elif face == "cool":   # half lids and a one-sided smirk
        eyes(g, {11: "LLLLL", 12: "RRRRR", 13: "AWKKA", 14: "aAKAa",
                 15: ".aaa."})
        paint(g, {16: [(17, "T")], 17: [(14, "TTT")]})
    elif face == "thinking":
        eyes(g, {10: ".AAA.", 11: "AKKWA", 12: "AKKKA", 13: "AAAAA",
                 14: "aAAAa", 15: ".aaa."})
        paint(g, {17: [(15, "TT")]})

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

    outline(g, key="R")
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


def main():
    out = HERE / "sprites-black"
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
    sheet.save(HERE / "black-cat.png")

    for phones in (False, True):
        for face in FACES:
            name = f"cat-{face}{'-headphones' if phones else ''}-32px.png"
            image(cat(face, phones)).save(out / name)
        used = {c for r in cat("neutral", phones) for c in r if c != "."}
        print(f"headphones={phones}: {len(used)} colours")


if __name__ == "__main__":
    main()
