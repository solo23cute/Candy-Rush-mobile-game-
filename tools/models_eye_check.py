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
import json
import re
import struct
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
    ids = [str(model["id"]) for model in models]
    if len(ids) != len(set(ids)):
        duplicates = sorted({model_id for model_id in ids if ids.count(model_id) > 1})
        sys.exit(f"models_eye_check: duplicate built-in character ids: {', '.join(duplicates)}")
    if len(models) < 24:
        sys.exit(f"models_eye_check: expected at least 24 built-in 3D characters, found {len(models)}")
    asset_refs = [str(model["glb"]) for model in models]
    duplicate_assets = sorted({path for path in asset_refs if asset_refs.count(path) > 1})
    if duplicate_assets:
        sys.exit(f"models_eye_check: multiple built-in characters share model assets: {', '.join(duplicate_assets)}")
    packaged_models = {
        path.relative_to(ASSETS).as_posix()
        for path in (ASSETS / "models").glob("*.glb")
    }
    registered_models = set(asset_refs)
    missing_models = sorted(registered_models - packaged_models)
    unregistered_models = sorted(packaged_models - registered_models)
    if missing_models:
        sys.exit(f"models_eye_check: registered models missing from app assets: {', '.join(missing_models)}")
    if unregistered_models:
        print(f"INFO: retained legacy GLB assets are not selectable built-in characters: {', '.join(unregistered_models)}")
    print(f"PASS: all {len(registered_models)} built-in character GLBs are present and registered exactly once")
    return models


def validate_glb(path: Path) -> tuple[bool, str]:
    """Validate the GLB container and the mesh attributes needed by the game loader."""
    try:
        data = path.read_bytes()
        if len(data) < 20:
            return False, "file is too small to contain a GLB header and JSON chunk"
        magic, version, declared_length = struct.unpack_from("<4sII", data, 0)
        if magic != b"glTF":
            return False, "missing glTF magic header"
        if version != 2:
            return False, f"unsupported GLB version {version} (expected 2)"
        if declared_length != len(data):
            return False, f"header length {declared_length} does not match file size {len(data)}"

        offset = 12
        document = None
        binary_chunks = 0
        while offset + 8 <= len(data):
            chunk_length, chunk_type = struct.unpack_from("<II", data, offset)
            offset += 8
            end = offset + chunk_length
            if end > len(data):
                return False, "chunk extends beyond end of file"
            chunk = data[offset:end]
            if chunk_type == 0x4E4F534A:
                if document is not None:
                    return False, "contains more than one JSON chunk"
                document = json.loads(chunk.rstrip(b"\\x00 \\t\\r\\n").decode("utf-8"))
            elif chunk_type == 0x004E4942:
                binary_chunks += 1
            offset = end
        if offset != len(data):
            return False, "trailing bytes after final GLB chunk"
        if not isinstance(document, dict):
            return False, "missing JSON document"
        meshes = document.get("meshes")
        if not isinstance(meshes, list) or not meshes:
            return False, "contains no meshes"
        accessors = document.get("accessors", [])
        primitive_count = 0
        for mesh_index, mesh in enumerate(meshes):
            primitives = mesh.get("primitives", []) if isinstance(mesh, dict) else []
            if not primitives:
                return False, f"mesh {mesh_index} contains no primitives"
            for primitive_index, primitive in enumerate(primitives):
                attrs = primitive.get("attributes", {})
                position = attrs.get("POSITION") if isinstance(attrs, dict) else None
                if not isinstance(position, int) or position < 0 or position >= len(accessors):
                    return False, f"mesh {mesh_index} primitive {primitive_index} has no valid POSITION accessor"
                accessor = accessors[position]
                if accessor.get("count", 0) <= 0 or accessor.get("type") != "VEC3":
                    return False, f"mesh {mesh_index} primitive {primitive_index} has an invalid POSITION accessor"
                indices = primitive.get("indices")
                if indices is not None and (not isinstance(indices, int) or indices < 0 or indices >= len(accessors)):
                    return False, f"mesh {mesh_index} primitive {primitive_index} has an invalid index accessor"
                primitive_count += 1
        if binary_chunks == 0 and document.get("buffers"):
            return False, "declares binary buffers but contains no BIN chunk"
        return True, f"{len(meshes)} mesh(es), {primitive_count} primitive(s)"
    except (OSError, ValueError, UnicodeDecodeError, struct.error, json.JSONDecodeError) as exc:
        return False, f"could not parse GLB: {exc}"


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
    models = built_in_models()

    # Keep the original high-resolution GLBs in the repository as source assets,
    # but do not silently package these duplicates into the Android APK. Validate
    # every source file so none is lost or corrupted before it is optimized and
    # intentionally promoted into the runtime assets folder.
    source_models = sorted(ROOT.glob("*.glb"))
    source_bytes = sum(path.stat().st_size for path in source_models)
    for source_model in source_models:
        valid_source, source_detail = validate_glb(source_model)
        if not valid_source:
            print(f"FAIL source model {source_model.name}: {source_detail}")
            all_ok = False
        else:
            print(f"PASS source model {source_model.name}: {source_detail}")
    if source_models:
        print(
            f"INFO: audited {len(source_models)} high-resolution source GLBs "
            f"({source_bytes / (1024 * 1024):.1f} MiB); they remain outside the APK "
            "until optimized and registered for gameplay"
        )

    for model in models:
        model_id = str(model["id"])
        name = str(model["name"])
        glb = ASSETS / str(model["glb"])
        if not glb.is_file():
            print(f"FAIL {name}: missing model asset {glb.relative_to(ROOT)}")
            all_ok = False
            continue
        valid_glb, glb_detail = validate_glb(glb)
        if not valid_glb:
            print(f"FAIL {name}: invalid {glb.relative_to(ROOT)}: {glb_detail}")
            all_ok = False
            continue
        print(f"PASS {name}: GLB loads structurally ({glb_detail})")

        if model["face_eyes"] and not model["tex"]:
            # The eyes are real eye balls added by GltfMeshLoader.faceEyes. The GLB has already
            # been checked above; only the separate texture-eye recolor tests do not apply.
            print(f"SKIP {name}: face eye balls are generated by the game; no texture-eye test needed")
            continue
        asset = ASSETS / (str(model["tex"]) if model["tex"] else str(model["glb"]))
        if not asset.is_file():
            print(f"FAIL {name}: missing texture asset {asset.relative_to(ROOT)}")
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
