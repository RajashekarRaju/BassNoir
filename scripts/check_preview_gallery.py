#!/usr/bin/env python3
"""Verify every debug gallery case has a matching Studio preview with an approved state ID."""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CASE = re.compile(r'^\s*(\w+)\(\s*"([^"]+)"\s*,\s*"([^"]+)"\s*,?\s*\)\s*,?\s*$', re.M)
PREVIEW = re.compile(
    r'@Preview\(\s*name\s*=\s*"([^"]+)"\s*,\s*group\s*=\s*"([^"]+)"\s*,'
    r'\s*widthDp\s*=\s*(\d+)\s*,\s*heightDp\s*=\s*(\d+)\s*,?\s*\)\s*'
    r'@Composable\s*private fun \w+\(\)\s*\{\s*'
    r'PreviewGalleryContent\(\s*(?:case\s*=\s*)?PreviewGalleryCase\.(\w+)\s*,?\s*\)\s*\}'
)


def check(source: str, valid_ids: set[str]) -> int:
    catalogue = re.search(r'enum class PreviewGalleryCase\([^)]*\)\s*\{(.*?)^\}', source, re.M | re.S)
    entries = CASE.findall(catalogue.group(1)) if catalogue else []
    cases = {name: (state_id, group) for name, state_id, group in entries}
    previews = PREVIEW.findall(source)
    if not cases or len(entries) != len(cases) or len(previews) != len(cases):
        raise ValueError("Gallery catalogue / Studio preview counts differ")

    seen = set()
    for state_id, group, width, height, name in previews:
        if name in seen:
            raise ValueError(f"Duplicate Studio wrapper: {name}")
        seen.add(name)
        if cases.get(name) != (state_id, group):
            raise ValueError(f"Incorrect preview metadata: {name}")
        if state_id not in valid_ids:
            raise ValueError(f"Unknown state ID: {state_id}")
        expected_height = {"02 Depth": 300, "03 Signal Path": 160}.get(group, 844)
        if (int(width), int(height)) != (390, expected_height):
            raise ValueError(f"Incorrect viewport: {name}")
    return len(previews)


if __name__ == "__main__":
    source = (ROOT / "app/src/debug/java/com/developersbreach/bassnoir/preview/AppPreviewGallery.kt").read_text()
    valid_ids = {state["id"] for state in json.loads((ROOT / "design/state-index.json").read_text())}
    try:
        count = check(source, valid_ids)
    except ValueError as error:
        raise SystemExit(str(error)) from None
    print(f"{count} gallery entries have matching Studio previews and approved state IDs.")
