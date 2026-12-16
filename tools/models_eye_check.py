#!/usr/bin/env python3
"""Checks every built-in 3D model of the game, in one run.

For each model in GameViewModel.builtInCharacters it runs:

  * tools/eye_check.py: a shop skin keeps the model eyes and paints its body.
    --only-eyes for whole-body models, --no-eyes for a model without eyes.
  * tools/maker_skin_check.py: My UV Skin keeps the model eyes and paints the
    pattern in the model own UV space (not run for a model without eyes).

The texture of a model with no texAsset (Puffle) is the atlas inside its .glb.
A model with faceEyes and no texAsset gets real eye balls on its face from the game code:
the skin paints its plain fur texture, so there are no texture eyes to check.

Usage:
    python3 tools/models_eye_check.py [--skin gold] [--size 512]

Exit code 0 means every model passes. Exit code 1 means at least one regression.
Needs Pillow: pip install pillow
"""

from __future__ import annotations

import argparse
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
VIEW_MODEL = ROOT / "app/src/main/java/com/example/ui/GameViewModel.kt"
ASSETS = ROOT / "app/src/main/assets"

# A model with its eyes spread over a small UV island has fewer eye pixels in the atlas.
# The eye-keep pass mark stays at 100%.
MIN_EYE_SHARE = {
    "char_bunny": "0.1",
    "char_fluffy16": "0.1",
    "char_fluffy18": "0.1",
    "char_puffle4": "0.1",
    "char_puffle6": "0.1",
}

# The atlas of Sketch Puffle has unused black space around the body. The eye rule takes that
# space for eyes, so the mask covers more than half of the empty atlas, while 100% of the
# visible body still takes the skin color.
MAX_MASK_SHARE = {
    "char_cute_penguin": "25.0",
    "char_fluffy17": "20.0",
    "char_puffle7": "45.0",
}

MODEL_RULE = re.compile(
    r'BuiltInCharacter\(\s*(?://[^\n]*\n\s*)*"(\w+)",\s*"([^"]+)",\s*"(models/[^"]+)",\s*0x[0-9A-Fa-f]+,(.*?)\n        \)',
    re.S,
)


def built_in_models() -> list[dict[str, object]]:
    text = VIEW_MODEL.read_text(encoding="utf-8")
    models = []
    for m in MODEL_RULE.finditer(text):
        body = m.group(4)
        tex = re.search(r'texAsset = "([^"]+)"', body)
        models.append({
            "id": m.group(1),
            "name": m.group(2),
            "glb": m.group(3),
            "tex": tex.group(1) if tex else None,
            "has_eyes": "hasEyes = true" in body,
            "only_eyes": "onlyEyes = true" in body,
            "face_eyes": "faceEyes = true" in body,
        })
    if not models:
        sys.exit("models_eye_check: cannot read builtInCharacters in GameViewModel.kt.")
    return models


def run(title: str, cmd: list[str]) -> bool:
    res = subprocess.run(cmd, cwd=ROOT, capture_output=True, text=True)
    ok = res.returncode == 0
    last = ""
    for line in res.stdout.splitlines():
        if line.startswith(("PASS", "FAIL")):
            last = line
    print(f"{'PASS' if ok else 'FAIL'} {title}")
    if last:
        print(f"     {last}")
    if not ok:
        print(res.stdout)
        print(res.stderr)
    return ok


def main() -> int:
    parser = argparse.ArgumentParser(description="Check every built-in 3D model keeps its eyes.")
    parser.add_argument("--skin", default="gold", help="shop skin id (default: gold)")
    parser.add_argument("--size", type=int, default=512, help="texture size the game uses")
    args = parser.parse_args()

    python = sys.executable
    all_ok = True
    for model in built_in_models():
        model_id = str(model["id"])
        name = str(model["name"])
        if model["face_eyes"] and not model["tex"]:
            # The eyes are real eye balls added by GltfMeshLoader.faceEyes, and the model's own
            # texture is a plain fur color drawn by the game. No skin can paint these eyes.
            print(f"SKIP {name}: face eye balls on the model (faceEyes), no texture eyes to keep")
            continue
        asset = ASSETS / (str(model["tex"]) if model["tex"] else str(model["glb"]))
        if not asset.is_file():
            print(f"FAIL {name}: cannot read {asset.relative_to(ROOT)}")
            all_ok = False
            continue
        eye_cmd = [
            python, "tools/eye_check.py", "--skin", args.skin, "--size", str(args.size),
            "--eyes-from", str(asset),
        ]
        if not model["has_eyes"]:
            eye_cmd.append("--no-eyes")
        else:
            if model["only_eyes"]:
                eye_cmd.append("--only-eyes")
            share = MIN_EYE_SHARE.get(model_id)
            if share:
                eye_cmd += ["--min-eye-share", share]
            max_share = MAX_MASK_SHARE.get(model_id)
            if max_share:
                eye_cmd += ["--max-mask-share", max_share]
        all_ok = run(f"{name}: shop skin keeps the eyes and paints the body", eye_cmd) and all_ok
        if not model["has_eyes"]:
            print(f"SKIP {name}: no eyes, so My UV Skin paints its whole body")
            continue
        maker_cmd = [python, "tools/maker_skin_check.py", "--model", str(asset), "--size", str(args.size)]
        if model["only_eyes"]:
            maker_cmd.append("--only-eyes")
        share = MIN_EYE_SHARE.get(model_id)
        if share:
            maker_cmd += ["--min-eye-share", share]
        all_ok = run(f"{name}: My UV Skin keeps the eyes and follows the model UV", maker_cmd) and all_ok
    if all_ok:
        print("PASS: every built-in 3D model keeps its eyes under a skin")
        return 0
    print("FAIL: at least one model loses its eyes or does not take the skin")
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
