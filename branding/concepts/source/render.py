"""Render concept sprites to PNG (nearest-neighbour only) plus a review sheet."""
import json
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).parent))
from sprites import CONCEPTS  # noqa: E402

OUT = Path(__file__).resolve().parent.parent / "sketches"
FACES = ("neutral", "happy", "thinking")


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


def to_image(grid, pal, flat=None):
    n = len(grid)
    im = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            if ch != ".":
                im.putpixel((x, y), rgb(flat or pal[ch]) + (255,))
    return im


def up(im, k):
    return im.resize((im.width * k, im.height * k), Image.NEAREST)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    sheet = Image.new("RGB", (1760, 1260), (236, 234, 228))
    draw = ImageDraw.Draw(sheet)
    data = {}
    for row, (name, c) in enumerate(CONCEPTS.items()):
        y = 20 + row * 415
        grids = {f: c["fn"](f) for f in FACES}
        mark = c["mark"]()
        size = len(grids["neutral"])
        k = 384 // size
        x = 20
        for face in FACES:
            im = to_image(grids[face], c["pal"])
            im.save(OUT / f"{name}-{face}-{size}px.png")
            bg = Image.new("RGB", (384, 384), (24, 27, 32) if face != "happy" else (250, 247, 240))
            big = up(im, k)
            bg.paste(big, (0, 0), big)
            sheet.paste(bg, (x, y))
            x += 400
        sil = up(to_image(grids["neutral"], c["pal"], flat="#111111"), 256 // size)
        sheet.paste(sil, (x, y), sil)
        m = to_image(mark, c["pal"])
        m.save(OUT / f"{name}-mark-16px.png")
        mx = x + 270
        for scale in (6, 3, 2, 1):
            big = up(m, scale)
            sheet.paste(big, (mx, y), big)
            mx_next = big.height
            y += mx_next + 12
        used = sorted({ch for r in grids["neutral"] for ch in r if ch != "."})
        print(f"{name}: {size}x{size}, {len(used)} colours")
        data[name] = {
            "size": size,
            "pal": c["pal"],
            "faces": {f: ["".join(r) for r in c["fn"](f)] for f in (*FACES, "blink")},
            "mark": ["".join(r) for r in mark],
        }
        draw.text((20, 20 + row * 415 + 388), name, fill=(0, 0, 0))
    sheet.save(OUT / "review-sheet.png")
    (OUT / "sprites.json").write_text(json.dumps(data), encoding="utf-8")


if __name__ == "__main__":
    main()
