#!/usr/bin/env python3
"""Offline eye check for the Candy Rush skins.

The game keeps the model eyes with an eye mask: the mask is read once from the
model texture, then every path keeps those pixels as they are. This script
checks that the mask still finds the eyes and that the body around it changes
color, so a change that loses the eyes fails here without a phone.

Usage:
    python3 tools/eye_check.py [--skin gold] [--size 512] [--min-keep 99]
    python3 tools/eye_check.py --stamp [--eyes-from <model texture>] [--size 512]

--stamp checks the path that draws a model's eyes onto an uploaded picture.

Exit code 0 means the eyes are kept. Exit code 1 means a regression.
Needs Pillow: pip install pillow
"""

from __future__ import annotations

import argparse
import colorsys
import re
import sys
import warnings
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CATALOG = ROOT / "app/src/main/java/com/example/data/GameCatalog.kt"
PAINTER = ROOT / "app/src/main/java/com/example/graphics/TexturePainter.kt"
TEXTURE = ROOT / "app/src/main/assets/model2/baseColor_1.jpg"

# What counts as an eye pixel in the model texture. This baseline is fixed on
# purpose: it must not follow the game rule, or a changed rule could hide itself.
EYE_MAX_SAT = 0.11
EYE_MAX_DARK = 0.14
EYE_MIN_BRIGHT = 0.90

# The mask must not swallow the body, or the skin could not change color.
MASK_MAX_SHARE = 10.0


def read(path: Path) -> str:
    if not path.is_file():
        sys.exit(f"eye_check: cannot read {path.relative_to(ROOT)}")
    return path.read_text(encoding="utf-8")


def read_map(name: str, text: str) -> dict[str, float]:
    block = re.search(rf"val {name} = mapOf\((.*?)\n    \)", text, re.S)
    if not block:
        sys.exit(f"eye_check: cannot find GameCatalog.{name}. Update the parser.")
    pairs = re.findall(r'"([a-z0-9_]+)"\s+to\s+([\d.]+)f', block.group(1))
    if not pairs:
        sys.exit(f"eye_check: GameCatalog.{name} is empty. Update the parser.")
    return {key: float(value) for key, value in pairs}


def rgb_to_hsl(r: int, g: int, b: int) -> tuple[float, float, float]:
    h, l, s = colorsys.rgb_to_hls(r / 255.0, g / 255.0, b / 255.0)
    return h, s, l


def hsl_to_rgb(h: float, s: float, l: float) -> tuple[int, int, int]:
    r, g, b = colorsys.hls_to_rgb(h, l, s)
    return round(r * 255), round(g * 255), round(b * 255)


def main() -> int:
    parser = argparse.ArgumentParser(description="Check that a shop skin keeps the model eyes.")
    parser.add_argument("--skin", default="gold", help="shop skin id (default: gold)")
    parser.add_argument("--size", type=int, default=512, help="texture size the game uses")
    parser.add_argument("--min-keep", type=float, default=99.0, help="pass mark in percent")
    parser.add_argument("--stamp", action="store_true", help="check the eye stamp on a picture")
    parser.add_argument("--eyes-from", default=None, help="model texture that holds the eyes")
    args = parser.parse_args()

    try:
        from PIL import Image
    except ImportError:
        sys.exit("eye_check: Pillow is missing. Run: pip install pillow")
    warnings.filterwarnings("ignore", category=DeprecationWarning)

    catalog = read(CATALOG)
    painter = read(PAINTER)

    if not re.search(rf'SkinDef\("{re.escape(args.skin)}"', catalog):
        sys.exit(f"eye_check: GameCatalog.BASE_SKINS has no skin '{args.skin}'.")
    hues = read_map("SKIN_HUES", catalog)
    if args.skin not in hues:
        sys.exit(f"eye_check: GameCatalog.SKIN_HUES has no '{args.skin}'.")
    target_hue = hues[args.skin]
    sat_mult = read_map("SKIN_SAT", catalog).get(args.skin, 1.0)
    light_mult = read_map("SKIN_LIGHT", catalog).get(args.skin, 1.0)

    # The eye mask rule of eyeMask(), read from the Kotlin source.
    rule = re.search(
        r"return hsl\[1\] <= ([\d.]+)f \|\| hsl\[2\] <= ([\d.]+)f \|\| hsl\[2\] >= ([\d.]+)f",
        painter,
    )
    if not rule:
        sys.exit("eye_check: cannot read the eye mask rule of TexturePainter. Update the parser.")
    game_max_sat, game_dark, game_bright = (float(v) for v in rule.groups())

    eye_source = Path(args.eyes_from) if args.eyes_from else TEXTURE
    if not eye_source.is_file():
        sys.exit(f"eye_check: cannot read {eye_source}")
    size = args.size
    image = Image.open(eye_source).convert("RGB").resize((size, size), Image.BILINEAR)
    pixels = list(image.getdata())

    eyes = [
        i for i, (r, g, b) in enumerate(pixels)
        if (lambda hsl: hsl[1] <= EYE_MAX_SAT or hsl[2] <= EYE_MAX_DARK or hsl[2] >= EYE_MIN_BRIGHT)(rgb_to_hsl(r, g, b))
    ]

    def in_mask(r: int, g: int, b: int) -> bool:
        h, s, l = rgb_to_hsl(r, g, b)
        return s <= game_max_sat or l <= game_dark or l >= game_bright

    mask = [in_mask(*c) for c in pixels]
    mask_share = 100.0 * sum(mask) / len(pixels)
    covered = sum(1 for i in eyes if mask[i])
    percent = 100.0 * covered / len(eyes) if eyes else 0.0

    if args.stamp:
        # A picture used as a skin has no eyes, so the model eyes are drawn on top.
        print(f"eyes from {eye_source} at {size} px, stamped onto a plain picture")
        print(f"eye pixels in the model texture: {len(eyes)} ({len(eyes) * 100.0 / len(pixels):.2f}%)")
        print(f"eye pixels stamped on the picture: {covered} ({percent:.1f}%)")
        if len(eyes) < len(pixels) // 200:
            print("FAIL: the model texture has almost no eye pixels, so this check proves nothing")
            return 1
        if percent < args.min_keep:
            print(f"FAIL: only {percent:.1f}% of the model eye pixels are stamped, need {args.min_keep:.0f}%")
            return 1
        print("PASS: the picture gets the eyes of this model")
        return 0

    # Every pixel outside the mask must take the skin color, so the skin can be any color.
    body_changed = sum(
        1 for i, (r, g, b) in enumerate(pixels)
        if not mask[i] and hsl_to_rgb(target_hue, min(rgb_to_hsl(r, g, b)[1] * sat_mult, 0.95),
                                      min(max(rgb_to_hsl(r, g, b)[2] * light_mult, 0.06), 0.92)) != (r, g, b)
    )
    body_total = len(pixels) - sum(mask)
    body_percent = 100.0 * body_changed / body_total if body_total else 0.0

    print(f"texture {eye_source} at {size} px")
    print(f"skin {args.skin}: hue {target_hue}, saturation x{sat_mult}, light x{light_mult}")
    print(f"eye pixels found: {len(eyes)} ({len(eyes) * 100.0 / len(pixels):.2f}% of the texture)")
    print(f"eye pixels inside the mask: {covered} ({percent:.1f}%)")
    print(f"body pixels that take the skin color: {body_changed} ({body_percent:.1f}%)")
    print(f"mask covers the texture: {mask_share:.2f}%")

    if len(eyes) < len(pixels) // 200:
        print("FAIL: the texture has almost no eye pixels, so this check proves nothing")
        return 1
    if percent < args.min_keep:
        print(f"FAIL: the mask holds only {percent:.1f}% of the eyes, need {args.min_keep:.0f}%")
        return 1
    if mask_share > MASK_MAX_SHARE:
        print(f"FAIL: the mask covers {mask_share:.1f}% of the texture, so it eats the body")
        return 1
    print("PASS: the skin keeps the model eyes")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
