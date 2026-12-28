#!/usr/bin/env python3
"""Normalize stable GitHub Releases to AndroVanta's former in-app ordering.

Order: published_at descending, then SemVer precedence and numeric +BUILD.
All assets are downloaded and verified before any release record is deleted.
Git tags are never deleted. Original publication timestamps are recorded in notes
because GitHub does not allow restoring the original published_at value. Since
GitHub resets per-asset download counters when a release record is recreated, the
historical total is added to a repository baseline used by the cumulative README badge.
"""
from __future__ import annotations

import base64
import hashlib
import json
import os
import re
import subprocess
import sys
import tempfile
from datetime import datetime, timezone
from functools import cmp_to_key
from pathlib import Path
from typing import Any

REPOSITORY = os.environ.get("GITHUB_REPOSITORY", "D1spell-tech/androvanta")
VERSION_PATTERN = re.compile(
    r"^[vV]?(\d+)\.(\d+)\.(\d+)(?:-([0-9A-Za-z.-]+))?(?:\+(\d+))?$"
)
CHECKSUM_PATTERN = re.compile(r"(?i)\b([0-9a-f]{64})\b")


def gh(*arguments: str, check: bool = True) -> str:
    command = ["gh", *arguments]
    if arguments[0] != "api":
        command.extend(["--repo", REPOSITORY])
    result = subprocess.run(
        command,
        check=False,
        text=True,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
    )
    if check and result.returncode:
        raise RuntimeError(result.stderr.strip() or f"gh {' '.join(arguments)} failed")
    return result.stdout.strip()


def release_timestamp(release: dict[str, Any]) -> datetime:
    raw = release.get("published_at") or release.get("created_at")
    if not raw:
        raise RuntimeError(f"Release {release.get('tag_name')} has no publication or creation timestamp")
    parsed = datetime.fromisoformat(str(raw).replace("Z", "+00:00"))
    if parsed.tzinfo is None:
        parsed = parsed.replace(tzinfo=timezone.utc)
    return parsed.astimezone(timezone.utc)


def compare_values(first: Any, second: Any) -> int:
    return (first > second) - (first < second)


def compare_prerelease(first: str, second: str) -> int:
    first_parts = first.split(".")
    second_parts = second.split(".")
    for first_part, second_part in zip(first_parts, second_parts):
        first_number = first_part.isdigit()
        second_number = second_part.isdigit()
        if first_number and second_number:
            comparison = compare_values(int(first_part), int(second_part))
        elif first_number:
            comparison = -1
        elif second_number:
            comparison = 1
        else:
            comparison = compare_values(first_part.lower(), second_part.lower())
        if comparison:
            return comparison
    return compare_values(len(first_parts), len(second_parts))


def compare_version_tags(first: str, second: str) -> int:
    first_match = VERSION_PATTERN.fullmatch(first.strip())
    second_match = VERSION_PATTERN.fullmatch(second.strip())
    if not first_match or not second_match:
        return compare_values(first.lower(), second.lower())

    first_parts = first_match.groups()
    second_parts = second_match.groups()
    for index in range(3):
        comparison = compare_values(int(first_parts[index]), int(second_parts[index]))
        if comparison:
            return comparison

    first_pre = first_parts[3]
    second_pre = second_parts[3]
    if first_pre is None and second_pre is not None:
        return 1
    if first_pre is not None and second_pre is None:
        return -1
    if first_pre is not None and second_pre is not None:
        comparison = compare_prerelease(first_pre, second_pre)
        if comparison:
            return comparison

    first_build = int(first_parts[4]) if first_parts[4] is not None else None
    second_build = int(second_parts[4]) if second_parts[4] is not None else None
    if first_build is None and second_build is not None:
        return -1
    if first_build is not None and second_build is None:
        return 1
    return compare_values(first_build or 0, second_build or 0)


def compare_releases(first: dict[str, Any], second: dict[str, Any]) -> int:
    first_time = release_timestamp(first)
    second_time = release_timestamp(second)
    if first_time != second_time:
        return -1 if first_time > second_time else 1
    return -compare_version_tags(first["tag_name"], second["tag_name"])


def sort_releases(releases: list[dict[str, Any]]) -> list[dict[str, Any]]:
    return sorted(releases, key=cmp_to_key(compare_releases))


def download_and_verify(release: dict[str, Any], directory: Path) -> list[Path]:
    tag = release["tag_name"]
    directory.mkdir(parents=True, exist_ok=True)
    gh("release", "download", tag, "--dir", str(directory), "--clobber")
    assets = release.get("assets") or []
    files = [directory / asset["name"] for asset in assets]
    if not files or any(not file.is_file() for file in files):
        raise RuntimeError(f"Could not download every asset for {tag}")
    for asset, file in zip(assets, files):
        if file.stat().st_size != int(asset["size"]):
            raise RuntimeError(f"Asset size mismatch for {tag}/{file.name}")

    apk = directory / "AndroVanta.apk"
    checksum = directory / "AndroVanta.apk.sha256"
    if apk.exists() and checksum.exists():
        match = CHECKSUM_PATTERN.search(checksum.read_text(encoding="utf-8"))
        if not match:
            raise RuntimeError(f"Invalid SHA-256 file for {tag}")
        actual = hashlib.sha256(apk.read_bytes()).hexdigest()
        if actual.lower() != match.group(1).lower():
            raise RuntimeError(f"SHA-256 mismatch for {tag}; refusing to rewrite release history")
    return files


def release_notes(release: dict[str, Any]) -> str:
    notes = str(release.get("body") or "").rstrip()
    original = release.get("published_at") or release.get("created_at") or "unknown"
    marker = f"Original publication time (UTC): {original}"
    if marker not in notes:
        notes = f"{notes}\n\n---\n{marker}".strip()
    return notes


def recreate(release: dict[str, Any], files: list[Path], latest: bool) -> None:
    tag = release["tag_name"]
    arguments = [
        "release", "create", tag, *(str(file) for file in files),
        "--title", str(release.get("name") or tag),
        "--notes", release_notes(release),
        "--verify-tag",
    ]
    if latest:
        arguments.append("--latest")
    gh(*arguments)


def release_exists(tag: str) -> bool:
    return subprocess.run(
        ["gh", "release", "view", tag, "--repo", REPOSITORY],
        check=False,
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
    ).returncode == 0


def flatten_paginated_json(payload: str) -> list[dict[str, Any]]:
    """Flatten gh api --paginate --slurp output into API records.

    Without --jq, --slurp returns one outer array containing each page array.
    Accept a plain record array too, which keeps the helper reusable in tests
    and avoids coupling callers to single-page versus multi-page responses.
    """
    parsed = json.loads(payload)
    if not isinstance(parsed, list):
        raise RuntimeError("Paginated GitHub API response must be a JSON array")
    if not parsed:
        return []
    if all(isinstance(item, dict) for item in parsed):
        return parsed
    if all(isinstance(page, list) for page in parsed):
        flattened = [item for page in parsed for item in page]
        if not all(isinstance(item, dict) for item in flattened):
            raise RuntimeError("Paginated GitHub API response contains non-object records")
        return flattened
    raise RuntimeError("Unexpected paginated GitHub API response shape")


def total_download_count(releases: list[dict[str, Any]]) -> int:
    return sum(
        int(asset.get("download_count") or 0)
        for release in releases
        for asset in release.get("assets") or []
    )


def update_download_baseline(increment: int) -> int:
    if increment <= 0:
        return 0
    path = f"repos/{REPOSITORY}/contents/.github/release-downloads-baseline.txt"
    current_file = json.loads(gh("api", path))
    encoded = current_file.get("content", "")
    current = int(base64.b64decode(encoded).decode("utf-8").strip() or "0")
    updated = current + increment
    content = base64.b64encode(f"{updated}\n".encode("utf-8")).decode("ascii")
    gh(
        "api",
        "--method",
        "PUT",
        path,
        "-f",
        "message=Preserve cumulative download count across release reordering",
        "-f",
        f"content={content}",
        "-f",
        f"sha={current_file['sha']}",
        "-f",
        "branch=main",
    )
    print(f"Preserved {increment} historical asset downloads; cumulative baseline is now {updated}.")
    return updated


def main() -> int:
    payload = gh(
        "api",
        "--paginate",
        "--slurp",
        f"repos/{REPOSITORY}/releases?per_page=100",
    )
    releases = flatten_paginated_json(payload)
    stable = [
        item for item in releases
        if not item.get("draft") and not item.get("prerelease")
    ]
    if len(stable) < 2:
        print("Release history already has fewer than two stable releases; nothing to reorder.")
        return 0

    newest_first = sort_releases(stable)
    original_download_total = total_download_count(stable)
    expected_order = [item["tag_name"] for item in newest_first]
    current_order = [item["tag_name"] for item in stable]
    if current_order == expected_order:
        print("Stable GitHub Releases already match the former in-app ordering.")
        return 0

    print("Release history is out of order. Downloading and verifying every asset before changing release records.")
    oldest_first = list(reversed(newest_first))
    with tempfile.TemporaryDirectory(prefix="androvanta-release-history-") as temporary:
        root = Path(temporary)
        files_by_tag: dict[str, list[Path]] = {}
        # Complete every backup and verification before deleting the first release record.
        for index, release in enumerate(oldest_first):
            safe_tag = re.sub(r"[^A-Za-z0-9._-]", "_", release["tag_name"])
            files_by_tag[release["tag_name"]] = download_and_verify(
                release,
                root / f"{index:04d}-{safe_tag}",
            )

        latest_tag = newest_first[0]["tag_name"]
        deleted: set[str] = set()
        try:
            for release in oldest_first:
                tag = release["tag_name"]
                gh("release", "delete", tag, "--yes")
                deleted.add(tag)

            for release in oldest_first:
                tag = release["tag_name"]
                recreate(release, files_by_tag[tag], latest=(tag == latest_tag))
                print(f"Recreated {tag} ({len(files_by_tag[tag])} assets)")
        except Exception:
            # Best-effort recovery from verified local copies if one recreation fails.
            print("Release reordering failed; restoring missing release records from verified backups.", file=sys.stderr)
            for release in oldest_first:
                tag = release["tag_name"]
                if tag in deleted and not release_exists(tag):
                    try:
                        recreate(release, files_by_tag[tag], latest=(tag == latest_tag))
                    except Exception as recovery_error:
                        print(f"Could not restore {tag}: {recovery_error}", file=sys.stderr)
            reset_downloads = total_download_count(
                [release for release in stable if release["tag_name"] in deleted]
            )
            if reset_downloads:
                try:
                    update_download_baseline(reset_downloads)
                except Exception as baseline_error:
                    print(f"Could not preserve cumulative download badge baseline: {baseline_error}", file=sys.stderr)
            raise

    verification = gh(
        "api",
        "--paginate",
        "--slurp",
        f"repos/{REPOSITORY}/releases?per_page=100",
    )
    verified_releases = flatten_paginated_json(verification)
    actual = [
        item["tag_name"]
        for item in verified_releases
        if not item.get("draft") and not item.get("prerelease")
    ]
    if actual[:len(expected_order)] != expected_order:
        raise RuntimeError(f"GitHub release order verification failed: {actual}")
    update_download_baseline(original_download_total)
    print("Stable GitHub Releases now match the former in-app order: publication time descending, then SemVer/build.")
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except Exception as error:
        print(f"Release history normalization failed: {error}", file=sys.stderr)
        raise SystemExit(1)
