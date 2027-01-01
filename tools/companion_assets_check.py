#!/usr/bin/env python3
"""Validate the 13 approved Companion Puffle GLB source payloads and catalog references."""
from pathlib import Path
import base64
import re
import struct
import sys

ROOT = Path(__file__).resolve().parents[1]
CATALOG = ROOT / "app/src/main/java/com/example/data/CompanionPuffles.kt"
SOURCE_DIR = ROOT / "app/src/main/assets/model_sources"
MODEL_DIR = ROOT / "app/src/main/assets/models"

source = CATALOG.read_text(encoding="utf-8")
referenced = set(re.findall(r'"(models/companion_[a-z0-9_]+\.glb)"', source))
mastered = re.search(r'MASTERED_DRIPPLE_MODEL\s*=\s*"(models/companion_[a-z0-9_]+\.glb)"', source)
if mastered:
    referenced.add(mastered.group(1))

if len(referenced) != 13:
    print(f"Expected 13 approved Companion Puffle models in catalog; found {len(referenced)}", file=sys.stderr)
    sys.exit(1)

failures = []
# The checked-in source payloads intentionally omit the generated "companion_"
# prefix; Gradle adds that prefix when materializing the final .glb filenames.
expected_sources = {Path(p).name.removeprefix("companion_") + ".b64" for p in referenced}
actual_sources = {p.name for p in SOURCE_DIR.glob("*.glb.b64")}
if actual_sources != expected_sources:
    failures.append(f"source/catalog mismatch: expected={sorted(expected_sources)}, actual={sorted(actual_sources)}")

for relative in sorted(referenced):
    name = Path(relative).name
    encoded = SOURCE_DIR / f"{name}.b64"
    if not encoded.is_file():
        failures.append(f"missing encoded source: {encoded.relative_to(ROOT)}")
        continue
    try:
        payload = re.sub(r"\s+", "", encoded.read_text(encoding="ascii"))
        data = base64.b64decode(payload, validate=True)
    except Exception as exc:
        failures.append(f"invalid base64 source {encoded.relative_to(ROOT)}: {exc}")
        continue
    if len(data) < 20:
        failures.append(f"too small to be GLB: {encoded.relative_to(ROOT)}")
        continue
    magic, version, total_length = struct.unpack_from("<4sII", data, 0)
    if magic != b"glTF" or version != 2 or total_length != len(data):
        failures.append(
            f"invalid GLB header: {encoded.relative_to(ROOT)} "
            f"(magic={magic!r}, version={version}, declared={total_length}, actual={len(data)})"
        )
    output = MODEL_DIR / name
    if output.exists() and output.read_bytes() != data:
        failures.append(f"materialized model differs from source: {output.relative_to(ROOT)}")

if failures:
    print("\n".join(failures), file=sys.stderr)
    sys.exit(1)

print(f"COMPANION_GLB_ASSETS_OK: {len(referenced)} encoded sources contain valid GLB v2 payloads.")
