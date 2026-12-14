#!/usr/bin/env python3
"""Write short release notes for the release APK workflow.

The notes give the version, the versionCode and the levels that this
release adds. The level count comes from GameCatalog.kt. The script
compares it with the same file at the previous v* tag, so the new range
is the levels after the old total.
"""

from __future__ import annotations

import argparse
import os
import re
import subprocess
import sys

GRADLE = "app/build.gradle.kts"
CATALOG = "app/src/main/java/com/example/data/GameCatalog.kt"


def git(*args: str) -> str:
    result = subprocess.run(("git", *args), capture_output=True, text=True)
    if result.returncode != 0:
        raise SystemExit(f"git {' '.join(args)} failed: {result.stderr.strip()}")
    return result.stdout


def read_at(ref: str, path: str) -> str | None:
    """The file at the given tag, or None when the tag does not have it."""
    try:
        return git("show", f"{ref}:{path}")
    except SystemExit:
        return None


def read_version(text: str) -> tuple[str, int]:
    name = re.search(r'versionName\s*=\s*"([^"]+)"', text)
    code = re.search(r"versionCode\s*=\s*(\d+)", text)
    if not name or not code:
        raise SystemExit(f"no versionName or versionCode in {GRADLE}")
    return name.group(1), int(code.group(1))


def count_levels(text: str) -> int:
    """Count the names in the LEVEL_NAMES list."""
    start = text.find("LEVEL_NAMES = listOf(")
    if start < 0:
        raise SystemExit(f"no LEVEL_NAMES list in {CATALOG}")
    end = text.find("\n    )", start)
    if end < 0:
        raise SystemExit("the LEVEL_NAMES list has no end")
    return len(re.findall(r'"[^"\\]*"', text[start:end]))


def previous_tag(tag: str) -> str | None:
    """The newest v* tag before this one, on the history of this tag."""
    try:
        found = git("tag", "--merged", f"{tag}^{{commit}}", "--list", "v*", "--sort=-v:refname").split()
    except SystemExit:
        found = git("tag", "--list", "v*", "--sort=-v:refname").split()
    tags = [t for t in found if t != tag]
    return tags[0] if tags else None


def build_body(
    version: str,
    code: int,
    total: int,
    old_total: int | None,
    old_tag: str | None,
    compare: str | None,
) -> str:
    lines = [f"## Candy Rush {version}", "", f"Version {version}, versionCode {code}.", ""]
    if old_total is None or total <= old_total:
        lines += ["No new levels in this release.", ""]
    else:
        since = f"Since {old_tag}: " if old_tag else ""
        if total - old_total == 1:
            lines += ["**New levels**", "", f"- {since}level {total} is new.", ""]
        else:
            first = old_total + 1
            lines += [
                "**New levels**",
                "",
                f"- {since}levels {first} to {total} are new ({total - old_total} levels).",
                "",
            ]
    if compare:
        lines += [f"**Full Changelog**: {compare}"]
    return "\n".join(lines).rstrip() + "\n"


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--tag", default=os.environ.get("GITHUB_REF_NAME", ""), help="the tag of this release")
    parser.add_argument("--previous", default=None, help="the tag to compare with (default: newest v* tag)")
    parser.add_argument("--out", default="release_notes.md", help="file to write")
    args = parser.parse_args()

    tag = args.tag.strip()
    if not tag:
        raise SystemExit("no tag: pass --tag or set GITHUB_REF_NAME")

    version, code = read_version(read_at(tag, GRADLE) or open(GRADLE, encoding="utf-8").read())
    total = count_levels(read_at(tag, CATALOG) or open(CATALOG, encoding="utf-8").read())

    old_tag = args.previous or previous_tag(tag)
    old_total = None
    if old_tag:
        old_catalog = read_at(old_tag, CATALOG)
        old_total = count_levels(old_catalog) if old_catalog else None

    server = os.environ.get("GITHUB_SERVER_URL", "https://github.com").rstrip("/")
    repo = os.environ.get("GITHUB_REPOSITORY", "")
    compare = f"{server}/{repo}/compare/{old_tag}...{tag}" if old_tag and repo else None

    body = build_body(version, code, total, old_total, old_tag, compare)
    with open(args.out, "w", encoding="utf-8") as handle:
        handle.write(body)
    print(body, end="")
    return 0


if __name__ == "__main__":
    sys.exit(main())
