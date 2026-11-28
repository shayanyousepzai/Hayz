"""Phase 1 concept sketches. Every pixel is placed by hand as (x, "chars") runs.

These are exploration sprites, not final assets. Outlines are added in code
(4-neighbour) so edge weight stays identical across poses.
"""

EMPTY = "."


def blank(size):
    return [[EMPTY] * size for _ in range(size)]


def paint(grid, runs):
    """runs: {y: [(x, "chars"), ...]}; '.' inside a run leaves the pixel alone."""
    for y, segments in runs.items():
        for x, chars in segments:
            for i, ch in enumerate(chars):
                if ch != EMPTY:
                    grid[y][x + i] = ch
    return grid


def outline(grid, key="K"):
    n = len(grid)
    edge = []
    for y in range(n):
        for x in range(n):
            if grid[y][x] != EMPTY:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                xx, yy = x + dx, y + dy
                if 0 <= xx < n and 0 <= yy < n and grid[yy][xx] not in (EMPTY, key):
                    edge.append((x, y))
                    break
    for x, y in edge:
        grid[y][x] = key
    return grid


def span(grid, y, x0, x1, ch):
    for x in range(x0, x1 + 1):
        grid[y][x] = ch


# ---------------------------------------------------------------- A: COMPANION
A_PAL = {
    "K": "#0F2A26", "G": "#3FD0A0", "D": "#23997D", "L": "#9AF0CB",
    "C": "#FFF0CC", "c": "#EBD29E", "S": "#FFB432", "W": "#FFFFFF", "P": "#FF8F8A",
}


def companion(face="neutral"):
    g = blank(32)
    body = {
        # head
        3: (13, 21), 4: (11, 23), 5: (10, 24), 6: (10, 25), 7: (9, 26),
        8: (9, 27), 9: (9, 28), 10: (9, 29), 11: (9, 29), 12: (9, 29),
        13: (9, 29), 14: (9, 29), 15: (10, 28), 16: (11, 27), 17: (13, 24),
        # torso
        18: (12, 20), 19: (11, 21), 20: (10, 22), 21: (10, 22), 22: (9, 22),
        23: (8, 22), 24: (8, 21), 25: (10, 21),
    }
    for y, (x0, x1) in body.items():
        span(g, y, x0, x1, "G")
    # tail, curling up behind
    paint(g, {
        18: [(3, "G")], 19: [(3, "GG")], 20: [(3, "GGG")], 21: [(3, "GGGG")],
        22: [(3, "GGGGGG")], 23: [(4, "GGGG")], 24: [(5, "DDDDD")],
        25: [(7, "DDD")],
    })
    # legs: far leg darker, near leg forward
    paint(g, {
        26: [(11, "DDD"), (17, "GGGG")], 27: [(11, "DDD"), (17, "GGGG")],
        28: [(11, "DDDD"), (17, "GGGGGG")],
    })
    # back plates
    paint(g, {
        5: [(9, "S")], 6: [(8, "SS")], 7: [(8, "S")],
        10: [(8, "S")], 11: [(7, "SS")], 12: [(8, "S")],
        15: [(9, "S")], 16: [(9, "SS")], 17: [(11, "SS")],
        19: [(10, "S")], 20: [(8, "SS")], 21: [(9, "S")],
    })
    # light and shade
    paint(g, {
        4: [(13, "LLLLLL")], 5: [(12, "LLL")], 6: [(11, "LL")], 7: [(11, "L")],
        15: [(11, "DD")], 16: [(12, "DDDD")], 17: [(14, "DDD")],
        18: [(13, "DD")], 23: [(9, "DD")],
        28: [(22, "C")],
    })
    # lower jaw and belly
    paint(g, {
        15: [(20, "CCCCCCCCC")], 16: [(18, "CCCCCCCCCC")], 17: [(18, "CCCCCCC")],
        18: [(16, "CCCCC")], 19: [(15, "CCCCCCC")], 20: [(15, "CCCCCCCC")],
        21: [(15, "CCCCCCCC")], 22: [(15, "CCCCCCCC")], 23: [(15, "CCCCCCCC")],
        24: [(15, "cCCCCCc")], 25: [(16, "cccc")],
    })
    # tiny arm: one forearm with an ink crease above and below, two claws
    paint(g, {
        19: [(18, "KKKK")], 20: [(18, "GGGGGGG")], 21: [(19, "GGGGGGG")],
        22: [(19, "KKKKG.G")],
    })
    paint(g, {10: [(27, "D")], 13: [(12, "PPP")]})

    if face == "neutral":
        paint(g, {
            7: [(17, "KK")], 8: [(16, "KWWK"), (24, "KK")],
            9: [(16, "KWKK"), (24, "WK")], 10: [(16, "KKKK"), (24, "KK")],
            11: [(16, "KKWK"), (24, "KK")], 12: [(17, "KK")],
            13: [(20, "K"), (28, "K")], 14: [(21, "KKKKKKK")],
            15: [(25, "W")],
        })
    elif face == "blink":
        paint(g, {
            10: [(16, "KKKK"), (24, "KK")],
            13: [(20, "K"), (28, "K")], 14: [(21, "KKKKKKK")],
            15: [(25, "W")],
        })
    elif face == "happy":
        paint(g, {
            8: [(17, "KK"), (24, "KK")], 9: [(16, "KGGK"), (23, "KGGK")],
            10: [(15, "KGGGGK")],
            13: [(20, "KKKKKKKKK")], 14: [(21, "KWPPPWK")], 15: [(22, "KKKKK")],
        })
    elif face == "thinking":
        paint(g, {
            5: [(17, "KKK")], 6: [(16, "K")],
            7: [(17, "KK"), (24, "KK")], 8: [(16, "KKWW"), (24, "KW")],
            9: [(16, "KKWW"), (24, "KK")], 10: [(16, "KKKK"), (24, "KK")],
            11: [(17, "KK")],
            13: [(27, "K")], 14: [(23, "KKKK")],
        })
    outline(g)
    if face == "thinking":
        paint(g, {1: [(29, "SS")], 2: [(29, "SS")], 4: [(27, "S")]})
    return g


# ------------------------------------------------------------------ B: HACKER
B_PAL = {
    "K": "#140B18", "R": "#FF4F7E", "r": "#BE2C63", "l": "#FF97AE",
    "H": "#4B4562", "h": "#322D45", "j": "#6B6488", "A": "#4DF2D2",
    "W": "#FFF8F0", "w": "#CFC6D8",
}


def hacker(face="neutral"):
    g = blank(32)
    head = {
        3: (14, 21), 4: (12, 24), 5: (11, 28), 6: (11, 29), 7: (11, 30),
        8: (11, 30), 9: (11, 30), 10: (11, 30), 11: (11, 30), 12: (12, 30),
        13: (13, 29), 14: (14, 27), 15: (15, 24),
    }
    for y, (x0, x1) in head.items():
        span(g, y, x0, x1, "R")
    # swept-back crest
    paint(g, {
        1: [(12, "r"), (17, "r")], 2: [(12, "rr"), (17, "rr")],
        3: [(12, "rr"), (17, "rr")], 4: [(10, "rr")], 5: [(9, "rr")],
        6: [(10, "r")],
    })
    # hood pushed back
    paint(g, {
        8: [(9, "hh")], 9: [(8, "hHH")], 10: [(7, "hHHH")], 11: [(7, "hHHHj")],
        12: [(7, "hHHHHj")], 13: [(7, "hHHHHHj")], 14: [(8, "hHHHHHj")],
        15: [(9, "hhHHHHj")],
    })
    torso = {
        16: (10, 21), 17: (9, 22), 18: (9, 22), 19: (9, 22), 20: (9, 22),
        21: (9, 22), 22: (10, 21), 23: (10, 21),
    }
    for y, (x0, x1) in torso.items():
        span(g, y, x0, x1, "H")
        g[y][x0] = "h"
        g[y][x0 + 1] = "h"
    paint(g, {16: [(13, "hhhhhhhh")], 23: [(12, "hhhhhhhhhh")]})
    # >_ chest mark
    paint(g, {18: [(12, "A")], 19: [(13, "A")], 20: [(12, "A"), (15, "AAA")]})
    # tail flicked high
    paint(g, {
        9: [(4, "R")], 10: [(3, "RR")], 11: [(2, "RR")], 12: [(1, "RRR")],
        13: [(1, "RR")], 14: [(1, "RRR")], 15: [(2, "RR")], 16: [(2, "RR")],
        17: [(2, "RR")], 18: [(2, "RRR")], 19: [(2, "RRRR")],
        20: [(3, "RRRRR")], 21: [(3, "RRRRRR")], 22: [(4, "rRRRRR")],
        23: [(6, "rrrr")],
    })
    paint(g, {12: [(2, "A")], 19: [(6, "r")]})
    # legs and sneakers
    paint(g, {
        24: [(11, "rrrr"), (17, "RRRR")], 25: [(11, "rrr"), (17, "RRRR")],
        26: [(11, "wwww"), (17, "WWWWW")], 27: [(11, "wwwww"), (17, "AAAAAAA")],
        28: [(11, "wwwww"), (17, "WWWWWWW")],
    })
    # sleeve and claws
    paint(g, {
        18: [(18, "KKKKK")], 19: [(18, "jjjjjjRR")], 20: [(19, "HHHHHRRR")],
        21: [(19, "KKKKK.R.R")],
    })
    # light and shade
    paint(g, {
        4: [(13, "llll")], 5: [(12, "ll")], 6: [(12, "l"), (25, "llll")],
        8: [(28, "r")], 13: [(14, "rrr")], 14: [(15, "rrrr")],
        15: [(16, "rrrrr")],
    })

    if face == "neutral":   # side-eye and smirk
        paint(g, {
            5: [(21, "KK")], 6: [(17, "KKKK")],
            8: [(16, "KKKKKKK")], 9: [(17, "WWWKK")], 10: [(17, "WWWKK")],
            11: [(18, "KKKK")],
            12: [(18, "K")], 13: [(19, "KKKKKKKKKKK")],
            14: [(25, "WW")],
        })
    elif face == "blink":
        paint(g, {
            5: [(21, "KK")], 6: [(17, "KKKK")], 10: [(16, "KKKKKKK")],
            12: [(18, "K")], 13: [(19, "KKKKKKKKKKK")], 14: [(25, "WW")],
        })
    elif face == "happy":   # open grin, two fangs
        paint(g, {
            6: [(18, "KKK")], 8: [(18, "KKK")], 9: [(17, "KRRRK")],
            10: [(16, "KRRRRRK")],
            11: [(18, "KKKKKKKKKKKK")], 12: [(19, "KWhhhhhWhK")],
            13: [(20, "KhhPPhhK")], 14: [(21, "KKKKKK")],
        })
    elif face == "thinking":   # narrowed, scanning
        paint(g, {
            6: [(17, "KKKKKK")], 8: [(16, "KKKKKKK")], 9: [(17, "AAKKA")],
            10: [(17, "KKKKK")], 13: [(22, "KKKKKKKK")], 14: [(26, "W")],
        })
    outline(g)
    if face == "thinking":
        paint(g, {1: [(24, "A.A.A")]})
    return g


B_PAL["P"] = "#FF97AE"


# -------------------------------------------------------------- C: MINIMALIST
C_PAL = {
    "K": "#1B1830", "Y": "#FFC52E", "y": "#E8930C", "W": "#FFF6DC",
}


def minimalist(face="neutral"):
    """16x16, no outline: the flat silhouette is the logo. Faces left."""
    g = blank(16)
    paint(g, {
        1: [(5, "YYYYYYY")],
        2: [(4, "YYYYYYYYY")],
        3: [(2, "YYYYYYYYYYY")],
        4: [(1, "YYYYYYYYYYYY")],
        5: [(1, "YYYYYYYYYYYY")],
        6: [(1, "YYYYYYYYYYYY"), (15, "y")],
        7: [(6, "YYYYYY"), (15, "y")],
        8: [(2, "YYYYYYYYY"), (14, "yy")],
        9: [(6, "YYYYY"), (14, "yy")],
        10: [(3, "YYYYYYYYY"), (13, "yy")],
        11: [(3, "Y"), (6, "YYYYYYyy")],
        12: [(6, "YYYYYyy")],
        13: [(6, "YY"), (10, "YY")],
        14: [(4, "yyyy"), (9, "yyy")],
    })
    paint(g, {10: [(6, "W")], 11: [(6, "WW")], 12: [(6, "WW")]})
    paint(g, {4: [(2, "y")]})
    if face == "neutral":
        paint(g, {3: [(6, "WK")], 4: [(6, "KK")], 7: [(1, "W")]})
    elif face == "blink":
        paint(g, {4: [(6, "KK")], 7: [(1, "W")]})
    elif face == "happy":
        paint(g, {3: [(6, "KK")], 4: [(5, "K..K")], 7: [(1, "W"), (4, "W")]})
    elif face == "thinking":   # jaw shut, eye up
        paint(g, {2: [(6, "KK")], 3: [(6, "KW")], 7: [(2, "YYYY")], 6: [(2, "KKKK")]})
    return g


# --------------------------------------------------- hand-drawn 16px head marks
def companion_mark():
    g = blank(16)
    paint(g, {
        2: [(4, "GGGGG")], 3: [(3, "GLLGGGG")], 4: [(2, "SGLGGGGG")],
        5: [(1, "SSGGGKWGGGG")], 6: [(2, "SGGGKKGGGGGGG")],
        7: [(2, "GGGGKKGGGGGDG")], 8: [(1, "SSGPPGGGGGGGGG")],
        9: [(2, "SGGGGGKKKKKKK")], 10: [(3, "GGGGCCCCCCWC")],
        11: [(3, "DDCCCCCCC")], 12: [(4, "DDCCC")],
    })
    return outline(g)


def hacker_mark():
    g = blank(16)
    paint(g, {
        1: [(4, "r..r")], 2: [(3, "rrRrrR")], 3: [(2, "rRllRRRR")],
        4: [(2, "RlRRKKKRRRR")], 5: [(1, "rRRRRRRRRRRRRR")],
        6: [(2, "RRRKKKKRRRRrR")], 7: [(1, "rRRRWWKKRRRRRR")],
        8: [(2, "RRRRRRRRRRRRR")], 9: [(2, "RRRKKKKKKKKKK")],
        10: [(3, "rRRRWRRRRWR")], 11: [(3, "hhrrrRRR")],
        12: [(2, "hHHHHAHAH")], 13: [(2, "hHHHHAHAH")],
    })
    return outline(g)


CONCEPTS = {
    "companion": {"pal": A_PAL, "fn": companion, "mark": companion_mark},
    "hacker": {"pal": B_PAL, "fn": hacker, "mark": hacker_mark},
    "minimalist": {"pal": C_PAL, "fn": minimalist, "mark": minimalist},
}
