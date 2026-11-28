"""Logo system and Android resources from the pixel grids. Run: python logo.py

Every vector is traced as one outline per colour, so there are no seams between
pixels at any scale.
"""
import math
import shutil
from pathlib import Path

from PIL import Image, ImageDraw

import mascot as M
import poses as P
import system as S

ROOT = Path(__file__).resolve().parent.parent
LOGO = ROOT / "logo"
RES = LOGO / "android" / "res"
INK, WHITE, PALE = "#0A0A0B", "#FFFFFF", "#E8E8EC"
# follows the default palette, so a different pick regenerates the icon background
ICON_BG = next(p for p in S.PALETTES.values() if p["pick"])["light"]["background"]


# ---------------------------------------------------------------- pixel marks
def crop(cells):
    x0, y0 = min(x for x, _ in cells), min(y for _, y in cells)
    return {(x - x0, y - y0): c for (x, y), c in cells.items()}


def cells_of(g):
    return crop({(x, y): c for y, r in enumerate(g) for x, c in enumerate(r)
                 if c in "#o"})


def full_mark():
    return cells_of(P.standing())


def head_mark():
    g = P.blank()
    P.head(g, 10, 10)
    P.eyes(g, 10, 10, "slit")
    return cells_of(g)


TINY = [    # 12-unit grid, drawn by hand for the status bar
    ".#.......#.",
    "###.....###",
    "###########",
    "###########",
    "####o###o##",
    "####o###o##",
    "###########",
    "###########",
    ".#########.",
    "..#######..",
]


def tiny_mark():
    return {(x, y): c for y, r in enumerate(TINY) for x, c in enumerate(r) if c != "."}


def size_of(cells):
    return max(x for x, _ in cells) + 1, max(y for _, y in cells) + 1


def grow(points):
    """Points plus their 4-neighbours: the dark-background rim."""
    return {(x + dx, y + dy) for x, y in points
            for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1))}


# -------------------------------------------------------------------- tracing
def loops(points):
    """Outline a set of unit cells as closed rectilinear loops."""
    edges = {}
    for x, y in points:
        for gap, a, b in (((0, -1), (x, y), (x + 1, y)),
                          ((1, 0), (x + 1, y), (x + 1, y + 1)),
                          ((0, 1), (x + 1, y + 1), (x, y + 1)),
                          ((-1, 0), (x, y + 1), (x, y))):
            if (x + gap[0], y + gap[1]) not in points:
                edges.setdefault(a, []).append(b)
    out = []
    while edges:
        start = min(edges)
        path, here, came = [start], start, (0, -1)
        while True:
            options = edges[here]

            def turn(n):        # prefer a right turn so diagonal cells stay apart
                d = (n[0] - here[0], n[1] - here[1])
                cross = came[0] * d[1] - came[1] * d[0]
                return -cross

            nxt = sorted(options, key=turn)[0]
            options.remove(nxt)
            if not options:
                del edges[here]
            came, here = (nxt[0] - here[0], nxt[1] - here[1]), nxt
            if here == start:
                break
            path.append(here)
        keep = []
        for i, p in enumerate(path):
            a, b = path[i - 1], path[(i + 1) % len(path)]
            if (p[0] - a[0]) * (b[1] - p[1]) != (p[1] - a[1]) * (b[0] - p[0]):
                keep.append(p)
        out.append(keep)
    return out


def num(v):
    return f"{v:.3f}".rstrip("0").rstrip(".")


def path_data(points, scale=1, ox=0, oy=0):
    parts = []
    for loop in loops(points):
        parts.append("M" + " L".join(
            f"{num(x * scale + ox)},{num(y * scale + oy)}" for x, y in loop) + " Z")
    return " ".join(parts)


def layers(cells, variant):
    """[(colour, set of cells)] painted back to front."""
    body = {p for p, c in cells.items() if c == "#"}
    eyes = {p for p, c in cells.items() if c == "o"}
    if variant == "light":
        return [(INK, body | eyes), (WHITE, eyes)]
    if variant == "dark":
        return [(PALE, grow(body | eyes)), (INK, body | eyes), (WHITE, eyes)]
    if variant == "mono-black":
        return [(INK, body)]
    return [(WHITE, body)]      # mono-white


def svg(cells, variant, margin=1, background=None):
    w, h = size_of(cells)
    vb = (-margin, -margin, w + margin * 2, h + margin * 2)
    parts = [f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{vb[0]} {vb[1]} {vb[2]} {vb[3]}" '
             f'width="{vb[2] * 16}" height="{vb[3] * 16}" shape-rendering="crispEdges">']
    if background:
        parts.append(f'<rect x="{vb[0]}" y="{vb[1]}" width="{vb[2]}" height="{vb[3]}" fill="{background}"/>')
    for colour, pts in layers(cells, variant):
        parts.append(f'<path fill="{colour}" d="{path_data(pts)}"/>')
    return "".join(parts) + "</svg>\n"


def raster(cells, variant, k, margin=1, background=None):
    w, h = size_of(cells)
    im = Image.new("RGBA", (w + margin * 2, h + margin * 2), (0, 0, 0, 0))
    if background:
        im.paste(M.rgba(background), (0, 0, im.width, im.height))
    for colour, pts in layers(cells, variant):
        for x, y in pts:
            im.putpixel((x + margin, y + margin), M.rgba(colour))
    return im.resize((im.width * k, im.height * k), Image.NEAREST)


def lockup(cells, theme):
    """Mark plus an empty name slot. The product has no name yet."""
    w, h = size_of(cells)
    ink, bg, variant = ((INK, ICON_BG, "light") if theme == "light"
                        else ("#F1F1F3", "#101013", "dark"))
    pad, text_x, width = 4, w + 8, w + 8 + 70
    parts = [f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{-pad} {-pad} {width} {h + pad * 2}" '
             f'width="{width * 8}" height="{(h + pad * 2) * 8}">',
             f'<rect x="{-pad}" y="{-pad}" width="{width}" height="{h + pad * 2}" fill="{bg}"/>',
             '<g shape-rendering="crispEdges">']
    parts += [f'<path fill="{c}" d="{path_data(p)}"/>' for c, p in layers(cells, variant)]
    parts.append('</g>')
    parts.append(f'<!-- NAME SLOT: replace the text, then convert it to outlines. -->'
                 f'<text x="{text_x}" y="{h * 0.72:.1f}" fill="{ink}" font-family="Space Grotesk, sans-serif" '
                 f'font-weight="700" font-size="{h * 0.62:.1f}" letter-spacing="-0.3">yourname</text></svg>\n')
    return "".join(parts)


# -------------------------------------------------------------------- android
def fit(cells, radius=33.0, step=0.25):
    """Largest scale that keeps every pixel inside the 66 dp safe circle."""
    w, h = size_of(cells)
    far = max(math.hypot(x + dx - w / 2, y + dy - h / 2)
              for x, y in cells for dx in (0, 1) for dy in (0, 1))
    scale = math.floor(radius / far / step) * step
    return scale, 54 - w * scale / 2, 54 - h * scale / 2


def vector(paths, dp, viewport):
    body = "".join(
        f'\n    <path\n        android:fillColor="{c}"\n        android:pathData="{d}" />'
        for c, d in paths)
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            f'    android:width="{dp}dp"\n    android:height="{dp}dp"\n'
            f'    android:viewportWidth="{viewport}"\n    android:viewportHeight="{viewport}">'
            f'{body}\n</vector>\n')


def argb(h):
    return "#FF" + h[1:]


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8", newline="\n")


def android(cells):
    scale, ox, oy = fit(cells)
    fg = [(argb(c), path_data(p, scale, ox, oy)) for c, p in layers(cells, "light")]
    mono = [(argb(INK), path_data(layers(cells, "mono-black")[0][1], scale, ox, oy))]
    write(RES / "drawable" / "ic_launcher_foreground.xml", vector(fg, 108, 108))
    write(RES / "drawable" / "ic_launcher_monochrome.xml", vector(mono, 108, 108))
    write(RES / "values" / "ic_launcher_background.xml",
          '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
          f'    <color name="ic_launcher_background">{ICON_BG}</color>\n</resources>\n')
    adaptive = ('<?xml version="1.0" encoding="utf-8"?>\n'
                '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
                '    <background android:drawable="@color/ic_launcher_background" />\n'
                '    <foreground android:drawable="@drawable/ic_launcher_foreground" />\n'
                '    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />\n'
                '</adaptive-icon>\n')
    for name in ("ic_launcher.xml", "ic_launcher_round.xml"):
        write(RES / "mipmap-anydpi-v26" / name, adaptive)
    tiny = {p for p, c in tiny_mark().items() if c == "#"}
    write(RES / "drawable" / "ic_stat_cat.xml",
          vector([("#FFFFFFFF", path_data(tiny, 2, 1, 2))], 24, 24))
    nodpi = RES / "drawable-nodpi"
    nodpi.mkdir(parents=True, exist_ok=True)
    for state in M.STATES:
        for layer in ("cat", "detail", "marks", "muted", "rim"):
            shutil.copyfile(M.OUT / state / f"layer-{layer}.png",
                            nodpi / f"cat_{state}_{layer}.png")
    return scale


# ------------------------------------------------------------------- previews
def icon_tile(cells, px, mask, background=ICON_BG, variant="light"):
    """What a launcher shows: the middle 72 of the 108 dp canvas, masked."""
    big = 108 * 12
    im = Image.new("RGBA", (big, big), M.rgba(background))
    scale, ox, oy = fit(cells)
    d = ImageDraw.Draw(im)
    for colour, pts in layers(cells, variant):
        for x, y in pts:
            d.rectangle((round((x * scale + ox) * 12), round((y * scale + oy) * 12),
                         round(((x + 1) * scale + ox) * 12) - 1,
                         round(((y + 1) * scale + oy) * 12) - 1), fill=M.rgba(colour))
    im = im.crop((18 * 12, 18 * 12, 90 * 12, 90 * 12))
    m = Image.new("L", im.size, 0)
    md = ImageDraw.Draw(m)
    box = (0, 0, im.width - 1, im.height - 1)
    if mask == "circle":
        md.ellipse(box, fill=255)
    elif mask == "square":
        md.rectangle(box, fill=255)
    else:
        md.rounded_rectangle(box, im.width // 4, fill=255)
    im.putalpha(m)
    return im.resize((px, px), Image.LANCZOS)   # launcher-style smoothing


def store_icon(cells, size=512, k=12):
    """Whole-number pixel size, drawn directly: no resampling at all."""
    art = raster(cells, "light", k, margin=0)
    im = Image.new("RGBA", (size, size), M.rgba(ICON_BG))
    im.alpha_composite(art, ((size - art.width) // 2, (size - art.height) // 2))
    return im.convert("RGB")


def previews():
    sheet = Image.new("RGB", (900, 470), "#5B6472")
    d = ImageDraw.Draw(sheet)
    for row, (label, cells) in enumerate((("full cat (default)", full_mark()),
                                          ("head (alternative)", head_mark()))):
        y = 20 + row * 220
        d.text((20, y), label, fill="#FFFFFF", font=M.font(18))
        x = 20
        for mask in ("circle", "rounded", "square"):
            im = icon_tile(cells, 160, mask)
            sheet.paste(im, (x, y + 30), im)
            x += 190
        for px in (96, 72, 48):
            im = icon_tile(cells, px, "circle")
            sheet.paste(im, (x, y + 30), im)
            x += px + 22
    sheet.save(LOGO / "app-icon-preview.png")

    note = Image.new("RGB", (420, 130), "#101013")
    tiny = {p for p, c in tiny_mark().items() if c == "#"}
    x = 20
    for k in (1, 2, 3, 4):                      # 24 dp at mdpi .. xxxhdpi
        im = Image.new("RGBA", (24 * k, 24 * k), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        for px, py in tiny:
            d.rectangle(((1 + 2 * px) * k, (2 + 2 * py) * k,
                         (3 + 2 * px) * k - 1, (4 + 2 * py) * k - 1), fill="#FFFFFF")
        note.paste(im, (x, 17), im)
        x += 24 * k + 30
    note.save(LOGO / "notification-preview.png")


def main():
    marks = {"mascot-primary": full_mark(), "mascot-icon": head_mark(),
             "mascot-tiny": tiny_mark()}
    for name, cells in marks.items():
        for variant in ("light", "dark", "mono-black", "mono-white"):
            write(LOGO / "svg" / f"{name}-{variant}.svg", svg(cells, variant))
            (LOGO / "png").mkdir(parents=True, exist_ok=True)
            for k in ((4, 16, 32) if name != "mascot-tiny" else (2, 4, 8)):
                im = raster(cells, variant, k)
                im.save(LOGO / "png" / f"{name}-{variant}-{im.width}x{im.height}.png")
    for theme, bg in (("light", ICON_BG), ("dark", "#101013")):
        write(LOGO / "svg" / f"logo-on-{theme}-background.svg",
              svg(full_mark(), theme, margin=6, background=bg))
        write(LOGO / "wordmark" / f"lockup-horizontal-{theme}.svg",
              lockup(head_mark(), theme))
    scale = android(full_mark())
    store_icon(full_mark()).save(LOGO / "android" / "play-store-icon-512.png")
    previews()
    print(f"logo written; launcher scale {scale} dp per pixel, head would be {fit(head_mark())[0]}")


if __name__ == "__main__":
    main()
