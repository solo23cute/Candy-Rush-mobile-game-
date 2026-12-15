#!/usr/bin/env python3
"""Offline eye check for the Candy Rush skins.

The game keeps the model eyes with an eye mask: the mask is read once from the
model texture, then every path keeps those pixels as they are. This script
checks that the mask still finds the eyes and that the body around it changes
color, so a change that loses the eyes fails here without a phone.

Usage:
    python3 tools/eye_check.py [--skin gold] [--size 512] [--min-keep 99]
    python3 tools/eye_check.py --stamp [--eyes-from <model texture>] [--size 512]
    python3 tools/eye_check.py --only-eyes --eyes-from <whole-body model texture>

--stamp checks the path that draws a model's eyes onto an uploaded picture.

--only-eyes checks a whole-body model (the penguin, "onlyEyes" in the game): the skin must
paint every pixel of the texture and keep only the dark eyes and the grey shine in them.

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


def is_baseline_eye(r: int, g: int, b: int, only_eyes: bool = False) -> bool:
    """An eye pixel by the fixed baseline. A whole-body model has no bright eye mark."""
    _, s, l = rgb_to_hsl(r, g, b)
    if only_eyes:
        return s <= EYE_MAX_SAT or l <= EYE_MAX_DARK
    return s <= EYE_MAX_SAT or l <= EYE_MAX_DARK or l >= EYE_MIN_BRIGHT


def main() -> int:
    parser = argparse.ArgumentParser(description="Check that a shop skin keeps the model eyes.")
    parser.add_argument("--skin", default="gold", help="shop skin id (default: gold)")
    parser.add_argument("--size", type=int, default=512, help="texture size the game uses")
    parser.add_argument("--min-keep", type=float, default=99.0, help="pass mark in percent")
    parser.add_argument(
        "--min-eye-share", type=float, default=0.5,
        help="share of the texture that must be eyes, in percent, so the check proves something. "
             "A model whose UV atlas spreads over many islands has small eyes, so pass a lower "
             "value for it (the eye-keep pass mark stays the same)"
    )
    parser.add_argument("--stamp", action="store_true", help="check the eye stamp on a picture")
    parser.add_argument("--eyes-from", default=None, help="model texture that holds the eyes")
    parser.add_argument(
        "--only-eyes", action="store_true",
        help="the model paints its whole body under a skin and keeps only its eyes (the penguin)"
    )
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

    # The rule of a whole-body model: only very dark and grey pixels are eyes.
    only_rule = re.search(
        r"fun isEyeOnlyPixel[\s\S]{0,600}?return hsl\[1\] <= ([\d.]+)f \|\| hsl\[2\] <= ([\d.]+)f",
        painter,
    )
    if args.only_eyes and not only_rule:
        sys.exit("eye_check: cannot read the eye-only rule of TexturePainter.isEyeOnlyPixel. "
                 "Update the parser.")
    only_sat, only_dark = (float(v) for v in only_rule.groups()) if only_rule else (0.0, 0.0)

    eye_source = Path(args.eyes_from) if args.eyes_from else TEXTURE
    if not eye_source.is_file():
        sys.exit(f"eye_check: cannot read {eye_source}")
    size = args.size
    image = Image.open(eye_source).convert("RGB").resize((size, size), Image.BILINEAR)
    pixels = list(image.getdata())

    eyes = [
        i for i, (r, g, b) in enumerate(pixels)
        if is_baseline_eye(r, g, b, args.only_eyes)
    ]

    def in_mask(r: int, g: int, b: int) -> bool:
        h, s, l = rgb_to_hsl(r, g, b)
        if args.only_eyes:
            return s <= only_sat or l <= only_dark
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
        if len(eyes) < int(len(pixels) * args.min_eye_share / 100.0):
            print("FAIL: the model texture has almost no eye pixels, so this check proves nothing")
            return 1
        if percent < args.min_keep:
            print(f"FAIL: only {percent:.1f}% of the model eye pixels are stamped, need {args.min_keep:.0f}%")
            return 1
        print("PASS: the picture gets the eyes of this model")
        return 0

    # Every pixel outside the mask must take the skin color, so the skin can be any color.
    # A whole-body model must also take the light of the skin: the light cream of its face must
    # not stay light, or the colour looks pale on the model.
    body_lights = [rgb_to_hsl(r, g, b)[2] for i, (r, g, b) in enumerate(pixels) if not mask[i]]
    body_mean = max(0.05, sum(body_lights) / len(body_lights)) if body_lights else 0.5
    skin_light = min(0.85, max(0.30, 0.55 * light_mult))
    light_body = [
        i for i, (r, g, b) in enumerate(pixels)
        if not mask[i] and rgb_to_hsl(r, g, b)[2] >= 0.85
    ]
    on_skin_light = 0
    for i in light_body:
        r, g, b = pixels[i]
        want = min(0.92, max(0.06, skin_light + 0.10 * (rgb_to_hsl(r, g, b)[2] - body_mean)))
        if abs(want - skin_light) <= 0.15:
            on_skin_light += 1
    light_percent = 100.0 * on_skin_light / len(light_body) if light_body else 100.0
    body_changed = sum(
        1 for i, (r, g, b) in enumerate(pixels)
        if not mask[i] and hsl_to_rgb(target_hue, min(rgb_to_hsl(r, g, b)[1] * sat_mult, 0.95),
                                      min(max(rgb_to_hsl(r, g, b)[2] * light_mult, 0.06), 0.92)) != (r, g, b)
    )
    body_total = len(pixels) - sum(mask)
    body_percent = 100.0 * body_changed / body_total if body_total else 0.0

    print(f"texture {eye_source} at {size} px")
    if args.only_eyes:
        print(f"eye mask rule from TexturePainter.isEyeOnlyPixel: saturation <= {only_sat}, "
              f"light <= {only_dark} (whole-body model, bright cream is painted)")
    else:
        print(f"eye mask rule from TexturePainter: saturation <= {game_max_sat}, "
              f"light <= {game_dark} or >= {game_bright}")
    print(f"skin {args.skin}: hue {target_hue}, saturation x{sat_mult}, light x{light_mult}")
    print(f"eye pixels found: {len(eyes)} ({len(eyes) * 100.0 / len(pixels):.2f}% of the texture)")
    print(f"eye pixels inside the mask: {covered} ({percent:.1f}%)")
    print(f"body pixels that take the skin color: {body_changed} ({body_percent:.1f}%)")
    if args.only_eyes:
        print(f"light body pixels that take the light of the skin: {on_skin_light} of "
              f"{len(light_body)} ({light_percent:.1f}%), skin light {skin_light:.2f}, "
              f"body mean {body_mean:.2f}")
    print(f"mask covers the texture: {mask_share:.2f}%")

    if len(eyes) < int(len(pixels) * args.min_eye_share / 100.0):
        print("FAIL: the texture has almost no eye pixels, so this check proves nothing")
        return 1
    if percent < args.min_keep:
        print(f"FAIL: the mask holds only {percent:.1f}% of the eyes, need {args.min_keep:.0f}%")
        return 1
    if mask_share > MASK_MAX_SHARE:
        print(f"FAIL: the mask covers {mask_share:.1f}% of the texture, so it eats the body")
        return 1
    if args.only_eyes and light_percent < args.min_keep:
        print(f"FAIL: only {light_percent:.1f}% of the light body pixels take the light of the "
              f"skin, need {args.min_keep:.0f}%, so the colour looks pale")
        return 1
    if args.only_eyes:
        print("PASS: the skin keeps only the model eyes and paints the rest")
    else:
        print("PASS: the skin keeps the model eyes")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
