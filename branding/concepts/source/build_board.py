"""Inline the sprite data into the board so concept-board.html is one file."""
from pathlib import Path

HERE = Path(__file__).resolve().parent
data = (HERE.parent / "sketches" / "sprites.json").read_text(encoding="utf-8")
template = (HERE / "board.template.html").read_text(encoding="utf-8")
assert template.count("/*SPRITES*/null") == 1
out = HERE.parent / "concept-board.html"
out.write_text(template.replace("/*SPRITES*/null", data), encoding="utf-8")
print(out)
