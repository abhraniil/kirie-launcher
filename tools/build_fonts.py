#!/usr/bin/env python3
"""Makes the fonts in app/src/main/res/font from the variable fonts of github.com/google/fonts.

    pip install fonttools
    python3 tools/build_fonts.py <folder with the original .ttf files>

Each font is cut down to the characters of Figtree (Latin; Android's own font fills in the rest) and
to the weights Kirie uses. Each is also made to sit like Figtree: about as wide at the same text size,
and with the same room over and under a line. So changing the font never moves or cuts anything.
The originals must not have a Reserved Font Name, as the results are changed versions.
"""
import sys
from pathlib import Path

from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

OUT = Path(__file__).resolve().parent.parent / "app/src/main/res/font"

# Name: how large it is drawn (so it is about as wide as Figtree), and axes to fix.
FONTS = {
    "inter": (0.95, {"opsz": 14}),
    "outfit": (1.03, {}),
    "nunito": (1.03, {}),
    "space_grotesk": (0.94, {}),
    "atkinson": (1.0, {}),
    "roboto_condensed": (0.98, {}),
    "literata": (0.95, {"opsz": 14}),
    "roboto_slab": (0.95, {}),
    "jetbrains_mono": (0.87, {}),
    "shantell": (0.92, {"INFM": 0, "BNCE": 0, "SPAC": 0}),
}


def build(name: str, source: Path, characters: set) -> None:
    scale, fixed = FONTS[name]
    font = TTFont(source)
    options = subset.Options()
    options.layout_features = ["kern", "mark", "mkmk", "ccmp", "locl", "tnum"]
    options.hinting = False
    cutter = subset.Subsetter(options)
    cutter.populate(unicodes=characters)
    cutter.subset(font)
    # Nunito is light for its weights, so each is taken from a little further on.
    light, bold = (450, 800) if name == "nunito" else (400, 700)
    font = instancer.instantiateVariableFont(font, {**fixed, "wght": (light, light, bold)})
    if name == "nunito":
        del font["avar"]
        weight = font["fvar"].axes[0]
        weight.minValue, weight.defaultValue, weight.maxValue = 400, 400, 700
    if "MVAR" in font:
        del font["MVAR"]
    units = round(font["head"].unitsPerEm / scale)
    font["head"].unitsPerEm = units
    up, down = round(units * 0.95), round(units * 0.25)
    hhea, os2 = font["hhea"], font["OS/2"]
    hhea.ascent, hhea.descent, hhea.lineGap = up, -down, 0
    os2.sTypoAscender, os2.sTypoDescender, os2.sTypoLineGap = up, -down, 0
    os2.usWinAscent, os2.usWinDescent = up, down
    font.save(OUT / f"{name}.ttf")


if __name__ == "__main__":
    characters = set(TTFont(OUT / "figtree.ttf").getBestCmap())
    for name in FONTS:
        build(name, Path(sys.argv[1]) / f"{name}.ttf", characters)
        print(name, (OUT / f"{name}.ttf").stat().st_size // 1024, "KB")
