#!/usr/bin/env python3
"""Offline check for My UV Skin on a custom model.

The skin maker saves a pattern. When the shop puts that skin on a model, the
game draws the pattern again in the model's own UV space
(TexturePainter.patternOnModelBitmap) and keeps the model eyes with the eye
mask. This script copies that rule in Python and checks the result:

  * the model eyes stay eyes (the model is still readable),
  * the body takes the pattern colors (the skin is visible),
  * each model texel takes the pattern hue of its own UV position, with the
    mirror repeat, so the pattern lines up on the model.

It also reads the game code and fails when the made-skin path stops using
patternOnModelBitmap, or when that function stops using the eye mask.

Usage:
    python3 tools/maker_skin_check.py [--size 512] [--repeat 3]
    python3 tools/maker_skin_check.py --model <model texture> [--size 512]

Exit code 0 means My UV Skin keeps the eyes and paints in the model UV space.
Exit code 1 means a regression.
Needs Pillow: pip install pillow
"""

from __future__ import annotations

import argparse
import colorsys
import io
import json
import math
import re
import struct
import sys
import warnings
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TEXTURE_PAINTER = ROOT / "app/src/main/java/com/example/graphics/TexturePainter.kt"
VIEW_MODEL = ROOT / "app/src/main/java/com/example/ui/GameViewModel.kt"
TEXTURE = ROOT / "app/src/main/assets/model2/baseColor_1.jpg"

# Fixed baseline, on purpose: it must not follow the game rule, or a changed
# rule could hide itself. Same numbers as tools/eye_check.py.
EYE_MAX_SAT = 0.11
EYE_MAX_DARK = 0.14
EYE_MIN_BRIGHT = 0.90
# On a pale texture the bright mark moves up by this much over the median light.
EYE_PALE_MARGIN = 0.02

# Two pattern colors, each a third of the hue circle away from the model body color, so
# "the body changed" and "this texel holds its own UV color" both mean something on every model.
PATTERN_HUE_OFFSET_A = 0.33
PATTERN_HUE_OFFSET_B = 0.66
PATTERN_SAT = 0.80
PATTERN_LIGHT = 0.50
PATTERN_CELLS = 8


def read(path: Path) -> str:
    if not path.is_file():
        sys.exit(f"maker_skin_check: cannot read {path.relative_to(ROOT)}")
    return path.read_text(encoding="utf-8")


def kotlin_function(text: str, name: str) -> str:
    """The body of a Kotlin function, from its header to the next function."""
    start = text.find(f"fun {name}")
    if start < 0:
        sys.exit(f"maker_skin_check: cannot find the function {name}. Update the parser.")
    rest = text[start:]
    nxt = rest.find("\n    fun ", 1)
    if nxt < 0:
        nxt = len(rest)
    return rest[:nxt]


def rgb_to_hsl(r: int, g: int, b: int) -> tuple[float, float, float]:
    h, l, s = colorsys.rgb_to_hls(r / 255.0, g / 255.0, b / 255.0)
    return h, s, l


def hsl_to_rgb(h: float, s: float, l: float) -> tuple[int, int, int]:
    r, g, b = colorsys.hls_to_rgb(h, l, s)
    return round(r * 255), round(g * 255), round(b * 255)


def is_baseline_eye(c: tuple[int, int, int], only_eyes: bool = False,
                    bright_cut: float = EYE_MIN_BRIGHT) -> bool:
    """An eye pixel by the fixed baseline. A whole-body model has no bright eye mark."""
    _, s, l = rgb_to_hsl(*c)
    if only_eyes:
        return s <= EYE_MAX_SAT or l <= EYE_MAX_DARK
    if l >= bright_cut:
        return True
    if bright_cut > EYE_MIN_BRIGHT and l >= EYE_MIN_BRIGHT:
        return False
    return s <= EYE_MAX_SAT or l <= EYE_MAX_DARK


def median_light(pixels: list[tuple[int, int, int]]) -> float:
    """TexturePainter.medianLight: every 7th pixel in 64 light buckets."""
    buckets = [0] * 64
    n = 0
    for i in range(0, len(pixels), 7):
        r, g, b = pixels[i]
        l = rgb_to_hsl(r, g, b)[2]
        buckets[min(63, int(l * 64))] += 1
        n += 1
    acc = 0
    for b in range(64):
        acc += buckets[b]
        if n and acc * 2 >= n:
            return (b + 0.5) / 64.0
    return 0.5


def open_texture(path: Path):
    """Opens a texture file, or the first picture inside a .glb model."""
    from PIL import Image
    if path.suffix.lower() != ".glb":
        return Image.open(path)
    data = path.read_bytes()
    off = 12
    js = None
    binc = None
    while off < len(data):
        clen, ctype = struct.unpack_from("<II", data, off)
        off += 8
        body = data[off:off + clen]
        if ctype == 0x4E4F534A:
            js = json.loads(body)
        elif ctype == 0x004E4942:
            binc = body
        off += clen
    if js is None or binc is None or not js.get("images"):
        sys.exit(f"maker_skin_check: no picture inside {path.name}")
    bv = js["bufferViews"][js["images"][0]["bufferView"]]
    start = bv.get("byteOffset", 0)
    return Image.open(io.BytesIO(binc[start:start + bv["byteLength"]]))


def hue_gap(a: float, b: float) -> float:
    d = abs(a - b) % 1.0
    return min(d, 1.0 - d)


def mirror_tile(v: int, size: int) -> int:
    """One texel of a mirrored tile, as TexturePainter.mirrorTile does."""
    m = v % (size * 2)
    return m if m < size else size * 2 - 1 - m


def eye_mask(source, size: int, feature) -> list[int]:
    """TexturePainter.eyeMask: the strongest detail pixel of each block, or 0."""
    hi_size = min(source.width, 512)
    if hi_size != source.width:
        hi = source.resize((hi_size, hi_size))
    elif size > hi_size:
        hi = source.resize((size, size))
    else:
        hi = source
    side = hi.width
    hi_px = list(hi.getdata())
    mask = [0] * (size * size)
    for y in range(size):
        y0 = y * side // size
        y1 = max(y0 + 1, min(side, ((y + 1) * side + size - 1) // size))
        for x in range(size):
            x0 = x * side // size
            x1 = max(x0 + 1, min(side, ((x + 1) * side + size - 1) // size))
            best = 0
            best_score = -1.0
            for yy in range(y0, y1):
                row = yy * side
                for xx in range(x0, x1):
                    c = hi_px[row + xx]
                    if feature(c):
                        score = abs(rgb_to_hsl(*c)[2] - 0.5)
                        if score > best_score:
                            best_score = score
                            best = c
            mask[y * size + x] = best
    return mask


def pattern_on_model(base, pattern, repeat: int, size: int, feature) -> list[tuple[int, int, int]]:
    """TexturePainter.patternOnModelBitmap, copied in Python."""
    out = base.resize((size, size)).convert("RGB")
    pat = pattern.resize((size, size)).convert("RGB")
    out_px = list(out.getdata())
    pat_px = list(pat.getdata())
    eyes = eye_mask(base, size, feature)

    light_sum = 0.0
    count = 0
    for i, c in enumerate(out_px):
        if eyes[i] != 0:
            continue
        light_sum += rgb_to_hsl(*c)[2]
        count += 1
    mean_light = max(0.08, light_sum / count if count else 0.5)

    r = max(1, repeat)
    result = [None] * (size * size)
    for y in range(size):
        for x in range(size):
            i = y * size + x
            if eyes[i] != 0:
                result[i] = eyes[i]
                continue
            p = pat_px[mirror_tile(y * r, size) * size + mirror_tile(x * r, size)]
            ph, ps, pl = rgb_to_hsl(*p)
            model_l = rgb_to_hsl(*out_px[i])[2]
            light = min(0.95, max(0.05, pl * (model_l / mean_light)))
            result[i] = hsl_to_rgb(ph, ps, light)
    return result


def main() -> int:
    parser = argparse.ArgumentParser(description="Check that My UV Skin keeps the model eyes and uses the model UV.")
    parser.add_argument("--model", default=None, help="model texture to check (default: model2/baseColor_1.jpg)")
    parser.add_argument("--size", type=int, default=512, help="texture size the game uses")
    parser.add_argument("--repeat", type=int, default=3, help="pattern repeat the maker saves")
    parser.add_argument("--min-keep", type=float, default=99.0, help="eye pass mark in percent")
    parser.add_argument("--min-uv", type=float, default=95.0, help="UV pass mark in percent")
    parser.add_argument(
        "--min-eye-share", type=float, default=0.5,
        help="share of the texture that must be eyes, in percent, so the check proves something. "
             "A model whose UV atlas spreads over many islands has small eyes, so pass a lower "
             "value for it (the eye-keep pass mark stays the same)"
    )
    parser.add_argument(
        "--only-eyes", action="store_true",
        help="the model paints its whole body under a skin and keeps only its eyes (the penguin)"
    )
    args = parser.parse_args()

    try:
        from PIL import Image, ImageDraw
    except ImportError:
        sys.exit("maker_skin_check: Pillow is missing. Run: pip install pillow")
    warnings.filterwarnings("ignore", category=DeprecationWarning)

    painter = read(TEXTURE_PAINTER)
    view_model = read(VIEW_MODEL)

    # 1. The game code must send the made skin through the model UV painter.
    made_path = kotlin_function(view_model, "madeSkinTexture")
    if "patternOnModelBitmap(" not in made_path or "base," not in made_path:
        sys.exit("maker_skin_check: GameViewModel.madeSkinTexture no longer paints the made skin "
                 "with TexturePainter.patternOnModelBitmap(base, ...). Update the parser or the code.")
    model_painter = kotlin_function(painter, "patternOnModelBitmap")
    if "eyeMask(" not in model_painter:
        sys.exit("maker_skin_check: TexturePainter.patternOnModelBitmap no longer uses eyeMask, "
                 "so the model would lose its eyes.")
    if "mirrorTile(" not in model_painter:
        sys.exit("maker_skin_check: TexturePainter.patternOnModelBitmap no longer repeats the pattern "
                 "with mirrorTile, so the pattern would not cover the model UV.")

    # 2. The eye mask rule of eyeMask(), read from the Kotlin source.
    rule = re.search(
        r"return hsl\[1\] <= ([\d.]+)f \|\| hsl\[2\] <= ([\d.]+)f \|\| hsl\[2\] >= ([\d.]+)f",
        painter,
    )
    if not rule:
        sys.exit("maker_skin_check: cannot read the eye mask rule of TexturePainter. Update the parser.")
    game_max_sat, game_dark, game_bright = (float(v) for v in rule.groups())

    # The rule of a whole-body model: only very dark and grey pixels are eyes.
    only_rule = re.search(
        r"fun isEyeOnlyPixel[\s\S]{0,600}?return hsl\[1\] <= ([\d.]+)f \|\| hsl\[2\] <= ([\d.]+)f",
        painter,
    )
    if args.only_eyes and not only_rule:
        sys.exit("maker_skin_check: cannot read the eye-only rule of TexturePainter.isEyeOnlyPixel. "
                 "Update the parser.")
    only_sat, only_dark = (float(v) for v in only_rule.groups()) if only_rule else (0.0, 0.0)

    # The bright rule of eyeMask(): the fixed bright mark (0.90) and the pale cut.
    mask_func = re.search(r"fun eyeMask\([\s\S]*?\n    \}", painter)
    if not mask_func:
        sys.exit("maker_skin_check: cannot find TexturePainter.eyeMask. Update the parser.")
    bright_rule = re.search(
        r"isFeaturePixel\(c, hsl\) && \(hsl\[2\] < ([\d.]+)f \|\| hsl\[2\] >= brightCut\)",
        mask_func.group(0),
    )
    if not bright_rule:
        sys.exit("maker_skin_check: TexturePainter.eyeMask no longer keeps isFeaturePixel with the "
                 "bright cut test (hsl[2] < X || hsl[2] >= brightCut). Update the parser or the code.")
    game_bright_floor = float(bright_rule.group(1))
    cut_rule = re.search(
        r"val brightCut = max\(([\d.]+)f, medianLight\(hiPixels\) \+ ([\d.]+)f\)",
        mask_func.group(0),
    )
    if not cut_rule:
        sys.exit("maker_skin_check: cannot read the bright cut of TexturePainter.eyeMask. "
                 "Update the parser.")
    cut_floor, cut_margin = float(cut_rule.group(1)), float(cut_rule.group(2))

    def in_game_mask(c: tuple[int, int, int]) -> bool:
        _, s, l = rgb_to_hsl(*c)
        if args.only_eyes:
            return s <= only_sat or l <= only_dark
        feature = s <= game_max_sat or l <= game_dark or l >= game_bright
        return feature and (l < game_bright_floor or l >= game_cut)

    # 3. Use the game rule when the game rule is the baseline, so this check is real.
    if (game_max_sat, game_dark, game_bright) != (EYE_MAX_SAT, EYE_MAX_DARK, EYE_MIN_BRIGHT):
        print("note: the game eye rule moved away from the fixed baseline "
              f"({game_max_sat}, {game_dark}, {game_bright}); the baseline decides the pass mark.")

    source_path = Path(args.model) if args.model else TEXTURE
    if not source_path.is_file():
        sys.exit(f"maker_skin_check: cannot read {source_path}")
    size = args.size
    model_image = open_texture(source_path).convert("RGB").resize((size, size), Image.BILINEAR)
    base_px = list(model_image.getdata())
    med = median_light(base_px)
    base_cut = max(EYE_MIN_BRIGHT, med + EYE_PALE_MARGIN)
    game_cut = max(cut_floor, med + cut_margin)

    eyes = [i for i, c in enumerate(base_px) if is_baseline_eye(c, args.only_eyes, base_cut)]
    if len(eyes) < int(len(base_px) * args.min_eye_share / 100.0):
        print(f"FAIL: {source_path.name} has almost no eye pixels, so this check proves nothing")
        return 1

    # A pattern of two colors, so a painted texel shows which color its UV position holds.
    # The middle of the body hue keeps both pattern colors far from the model color.
    sx = sy = 0.0
    for c in base_px:
        h, s, _ = rgb_to_hsl(*c)
        if s >= 0.15:
            sx += math.cos(2 * math.pi * h)
            sy += math.sin(2 * math.pi * h)
    body_hue = (math.atan2(sy, sx) / (2 * math.pi)) % 1.0 if (sx or sy) else 0.1
    pattern_hue_a = (body_hue + PATTERN_HUE_OFFSET_A) % 1.0
    pattern_hue_b = (body_hue + PATTERN_HUE_OFFSET_B) % 1.0
    pattern_image = Image.new("RGB", (size, size))
    draw = ImageDraw.Draw(pattern_image)
    cell = max(1, size // PATTERN_CELLS)
    for gy in range(0, size, cell):
        for gx in range(0, size, cell):
            hue = pattern_hue_a if ((gx // cell) + (gy // cell)) % 2 == 0 else pattern_hue_b
            draw.rectangle([gx, gy, gx + cell - 1, gy + cell - 1],
                           fill=hsl_to_rgb(hue, PATTERN_SAT, PATTERN_LIGHT))
    pat_px = list(pattern_image.getdata())

    painted = pattern_on_model(model_image, pattern_image, args.repeat, size, in_game_mask)

    # The model eyes must still look like eyes, and must not take a pattern color.
    kept = sum(1 for i in eyes if is_baseline_eye(painted[i], args.only_eyes, base_cut))
    keep_percent = 100.0 * kept / len(eyes)

    # The body must take the pattern colors, or the skin would not show at all.
    eye_set = set(eyes)
    body = [i for i in range(len(base_px)) if i not in eye_set]
    changed = sum(1 for i in body if painted[i] != base_px[i])
    body_percent = 100.0 * changed / len(body) if body else 0.0

    # Each texel must take the hue of its own UV position, with the mirror repeat.
    r = max(1, args.repeat)
    on_uv = 0
    compare = 0
    both_colors = set()
    for i in body:
        x = i % size
        y = i // size
        expected = pat_px[mirror_tile(y * r, size) * size + mirror_tile(x * r, size)]
        if hue_gap(rgb_to_hsl(*expected)[0], rgb_to_hsl(*base_px[i])[0]) < 0.08:
            continue  # the model color is too close to this pattern color to tell them apart
        compare += 1
        if hue_gap(rgb_to_hsl(*painted[i])[0], rgb_to_hsl(*expected)[0]) <= 0.03:
            on_uv += 1
            both_colors.add(round(rgb_to_hsl(*expected)[0], 2))
    uv_percent = 100.0 * on_uv / compare if compare else 0.0

    print(f"model {source_path.name} at {size} px, pattern repeat {args.repeat}")
    print(f"made skin path: GameViewModel.madeSkinTexture uses TexturePainter.patternOnModelBitmap")
    if args.only_eyes:
        print(f"eye mask rule from TexturePainter.isEyeOnlyPixel: saturation <= {only_sat}, "
              f"light <= {only_dark} (whole-body model, bright cream is painted)")
    else:
        print(f"eye mask rule from TexturePainter: saturation <= {game_max_sat}, "
              f"light <= {game_dark} or >= {game_bright}, bright cut {game_cut:.3f} "
              f"(texture median light {med:.3f})")
    print(f"eye pixels in the model texture: {len(eyes)} ({len(eyes) * 100.0 / len(base_px):.2f}%)")
    print(f"eye pixels that stay eyes on the made skin: {kept} ({keep_percent:.1f}%)")
    print(f"body pixels that take a pattern color: {changed} ({body_percent:.1f}%)")
    print(f"body pixels that take the pattern hue of their UV position: {on_uv} of {compare} "
          f"({uv_percent:.1f}%, {len(both_colors)} pattern colors seen)")

    if keep_percent < args.min_keep:
        print(f"FAIL: only {keep_percent:.1f}% of the model eyes stay, need {args.min_keep:.0f}%")
        return 1
    if body_percent < 95.0:
        print(f"FAIL: only {body_percent:.1f}% of the body takes the pattern, so the skin is not painted")
        return 1
    if compare < len(body) // 10:
        print("FAIL: the pattern colors are too close to the model colors, so this check proves nothing")
        return 1
    if len(both_colors) < 2:
        print("FAIL: only one pattern color showed up, so the UV mapping is not proven")
        return 1
    if uv_percent < args.min_uv:
        print(f"FAIL: only {uv_percent:.1f}% of the body takes the pattern hue of its UV position, "
              f"need {args.min_uv:.0f}%")
        return 1
    print("PASS: My UV Skin keeps the model eyes and paints the pattern in the model UV space")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
