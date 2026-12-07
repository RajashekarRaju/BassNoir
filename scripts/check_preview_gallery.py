#!/usr/bin/env python3
"""Verify every debug gallery case has a matching Studio preview with an approved state ID."""
import json
import re
from pathlib import Path

root = Path(__file__).resolve().parents[1]
source = (root / 'app/src/debug/java/com/developersbreach/bassnoir/preview/AppPreviewGallery.kt').read_text()
valid_ids = {state['id'] for state in json.loads((root / 'design/state-index.json').read_text())}
cases = dict((name, (state_id, group)) for name, state_id, group in re.findall(
    r'^    (\w+)\("([^"]+)", "([^"]+)"\),', source, re.M))
previews = re.findall(
    r'@Preview\(name = "([^"]+)", group = "([^"]+)", widthDp = 390, heightDp = (\d+)\)'
    r'\s*@Composable\s*private fun \w+\(\) = PreviewGalleryContent\(PreviewGalleryCase\.(\w+)\)', source)
assert cases and len(previews) == len(cases), 'Gallery catalogue / Studio preview counts differ'
seen = set()
for state_id, group, height, name in previews:
    assert name not in seen, f'Duplicate Studio wrapper: {name}'
    seen.add(name)
    assert cases[name] == (state_id, group), f'Incorrect preview metadata: {name}'
    assert state_id in valid_ids, f'Unknown state ID: {state_id}'
    expected_height = 300 if group == '02 Depth' else 160 if group == '03 Signal Path' else 844
    assert int(height) == expected_height, f'Incorrect viewport: {name}'
assert seen == cases.keys(), 'Gallery case missing a Studio wrapper'
print(f'{len(cases)} gallery entries have matching Studio previews and approved state IDs.')
