#!/usr/bin/env python3
"""Validate the bundled Companion Puffle GLBs against the Kotlin catalog."""
from pathlib import Path
import re
import struct
import sys

ROOT = Path(__file__).resolve().parents[1]
CATALOG = ROOT / "app/src/main/java/com/example/data/CompanionPuffles.kt"
MODEL_DIR = ROOT / "app/src/main/assets/models"

source = CATALOG.read_text(encoding="utf-8")
referenced = set(re.findall(r'"(models/companion_[a-z0-9_]+\\.glb)"', source))
mastered = re.search(r'MASTERED_DRIPPLE_MODEL\\s*=\\s*"(models/companion_[a-z0-9_]+\\.glb)"', source)
if mastered:
    referenced.add(mastered.group(1))

if len(referenced) != 13:
    print(f"Expected 13 approved Companion Puffle models in catalog; found {len(referenced)}", file=sys.stderr)
    sys.exit(1)

failures = []
for relative in sorted(referenced):
    path = ROOT / "app/src/main/assets" / relative
    if not path.is_file():
        failures.append(f"missing: {path.relative_to(ROOT)}")
        continue
    data = path.read_bytes()
    if len(data) < 20:
        failures.append(f"too small to be GLB: {path.relative_to(ROOT)}")
        continue
    magic, version, total_length = struct.unpack_from("<4sII", data, 0)
    if magic != b"glTF" or version != 2 or total_length != len(data):
        failures.append(
            f"invalid GLB header: {path.relative_to(ROOT)} "
            f"(magic={magic!r}, version={version}, declared={total_length}, actual={len(data)})"
        )

actual = {p.relative_to(ROOT / "app/src/main/assets").as_posix() for p in MODEL_DIR.glob("companion_*.glb")}
expected = {p.removeprefix("models/") for p in referenced}
if actual != expected:
    failures.append(f"catalog/file mismatch: expected={sorted(expected)}, actual={sorted(actual)}")

if failures:
    print("\\n".join(failures), file=sys.stderr)
    sys.exit(1)

print(f"COMPANION_GLB_ASSETS_OK: {len(referenced)} catalog models exist and have valid GLB v2 headers.")
