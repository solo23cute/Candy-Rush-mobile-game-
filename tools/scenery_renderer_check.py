#!/usr/bin/env python3
"""Verify that each illustrated-world accent references a real rendered 3D prop."""

from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ENGINE = ROOT / "app/src/main/java/com/example/engine/CandyRushEngine.kt"
RENDERER = ROOT / "app/src/main/java/com/example/engine/CandyRushGLRenderer.kt"


def main() -> int:
    engine = ENGINE.read_text(encoding="utf-8")
    renderer = RENDERER.read_text(encoding="utf-8")

    enum_match = re.search(r"enum class SceneryKind\\s*\\{([\\s\\S]*?)\\n\\}", engine)
    if not enum_match:
        print("FAIL: cannot locate SceneryKind enum")
        return 1
    enum_kinds = set(re.findall(r"\\b([A-Z][A-Z0-9_]*)\\b", enum_match.group(1)))

    accent_match = re.search(
        r"internal fun newSetAccentKind\\(themeIndex: Int\\): SceneryKind\\? = "
        r"when \\(themeIndex\\) \\{([\\s\\S]*?)\\n\\}",
        engine,
    )
    if not accent_match:
        print("FAIL: cannot locate newSetAccentKind mapping")
        return 1
    entries = re.findall(
        r"^\\s*(\\d+)\\s*->\\s*SceneryKind\\.([A-Z][A-Z0-9_]*)",
        accent_match.group(1),
        re.MULTILINE,
    )
    mapping = {int(theme): kind for theme, kind in entries}
    expected_themes = set(range(53, 81))
    missing_themes = sorted(expected_themes - set(mapping))
    extra_themes = sorted(set(mapping) - expected_themes)
    if missing_themes or extra_themes or len(entries) != len(mapping):
        print(
            "FAIL: accent theme coverage mismatch "
            f"(missing={missing_themes}, extra={extra_themes}, duplicate_entries={len(entries) - len(mapping)})"
        )
        return 1

    renderer_kinds = set(re.findall(r"SceneryKind\\.([A-Z][A-Z0-9_]*)\\s*->", renderer))
    invalid = sorted({
        kind for kind in mapping.values()
        if kind not in enum_kinds or kind not in renderer_kinds
    })
    if invalid:
        print(f"FAIL: accent props missing an enum or renderer implementation: {', '.join(invalid)}")
        return 1

    print(f"PASS: all {len(mapping)} illustrated themes (53–80) have a registered 3D accent")
    print(f"PASS: all {len(set(mapping.values()))} accent prop types exist and have renderer cases")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
