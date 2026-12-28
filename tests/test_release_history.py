#!/usr/bin/env python3
"""Regression tests for GitHub release ordering used by Android's former History screen."""
from __future__ import annotations

import importlib.util
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SCRIPT_PATH = ROOT / "scripts" / "reorder-release-history.py"
SPEC = importlib.util.spec_from_file_location("release_history", SCRIPT_PATH)
if SPEC is None or SPEC.loader is None:
    raise RuntimeError(f"Could not load {SCRIPT_PATH}")
RELEASE_HISTORY = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(RELEASE_HISTORY)


def release(tag: str, published_at: str) -> dict[str, str]:
    return {
        "tag_name": tag,
        "published_at": published_at,
        "created_at": published_at,
    }


class ReleaseOrderingTests(unittest.TestCase):
    def test_publication_time_is_primary_not_api_or_build_order(self) -> None:
        releases = [
            release("v0.1.0+95", "2026-12-27T17:58:36Z"),
            release("v0.1.0+117", "2026-12-27T18:55:26Z"),
            release("v0.1.0+54", "2026-12-27T17:21:25Z"),
        ]
        ordered = RELEASE_HISTORY.sort_releases(releases)
        self.assertEqual(
            ["v0.1.0+117", "v0.1.0+95", "v0.1.0+54"],
            [item["tag_name"] for item in ordered],
        )

    def test_semver_and_numeric_build_are_tie_breakers(self) -> None:
        instant = "2026-12-27T18:00:00Z"
        releases = [
            release("v0.1.0+9", instant),
            release("v0.1.0+117", instant),
            release("v0.2.0+1", instant),
        ]
        ordered = RELEASE_HISTORY.sort_releases(releases)
        self.assertEqual(
            ["v0.2.0+1", "v0.1.0+117", "v0.1.0+9"],
            [item["tag_name"] for item in ordered],
        )

    def test_prerelease_precedence_matches_semver(self) -> None:
        instant = "2026-12-27T18:00:00Z"
        releases = [
            release("v1.0.0-rc.2+20", instant),
            release("v1.0.0+3", instant),
            release("v1.0.0-rc.10+1", instant),
            release("v1.0.0-alpha.1+9", instant),
        ]
        ordered = RELEASE_HISTORY.sort_releases(releases)
        self.assertEqual(
            [
                "v1.0.0+3",
                "v1.0.0-rc.10+1",
                "v1.0.0-rc.2+20",
                "v1.0.0-alpha.1+9",
            ],
            [item["tag_name"] for item in ordered],
        )

    def test_download_totals_include_every_asset(self) -> None:
        releases = [
            {"assets": [{"download_count": 6}, {"download_count": 1}]},
            {"assets": [{"download_count": 7}, {"download_count": None}]},
        ]
        self.assertEqual(14, RELEASE_HISTORY.total_download_count(releases))

    def test_flatten_paginated_response_from_gh_slurp(self) -> None:
        payload = """
        [
          [
            {"tag_name": "v0.1.0+3"},
            {"tag_name": "v0.1.0+2"}
          ],
          [
            {"tag_name": "v0.1.0+1"}
          ]
        ]
        """
        flattened = RELEASE_HISTORY.flatten_paginated_json(payload)
        self.assertEqual(
            ["v0.1.0+3", "v0.1.0+2", "v0.1.0+1"],
            [item["tag_name"] for item in flattened],
        )

    def test_flatten_paginated_response_accepts_single_page(self) -> None:
        payload = '[{"tag_name": "v0.1.0+1"}]'
        flattened = RELEASE_HISTORY.flatten_paginated_json(payload)
        self.assertEqual(["v0.1.0+1"], [item["tag_name"] for item in flattened])

    def test_flatten_paginated_response_accepts_empty_pages(self) -> None:
        self.assertEqual([], RELEASE_HISTORY.flatten_paginated_json("[]"))

    def test_publication_timestamp_falls_back_to_created_at(self) -> None:
        older = release("v0.1.0+10", "2026-12-27T17:00:00Z")
        fallback = {"tag_name": "v0.1.0+11", "created_at": "2026-12-27T18:00:00Z"}
        ordered = RELEASE_HISTORY.sort_releases([older, fallback])
        self.assertEqual(["v0.1.0+11", "v0.1.0+10"], [item["tag_name"] for item in ordered])


if __name__ == "__main__":
    unittest.main()
