#!/usr/bin/env python3
"""Summarize native meter READINGS by revision, after checking private archive integrity."""
import argparse
import hashlib
import json
from pathlib import Path
import re


def verify_archive(root):
    for line in (root / 'SHA256SUMS').read_text().splitlines():
        digest, name = line.split('  ', 1)
        path = (root / name).resolve()
        if not path.is_relative_to(root.resolve()):
            raise ValueError('Manifest path escapes archive')
        if hashlib.sha256(path.read_bytes()).hexdigest() != digest:
            raise ValueError(f'Checksum mismatch: {name}')


def summarize(log):
    groups = {}
    for line in log.splitlines():
        row = dict(re.findall(r'(\w+)=(\S+)', line))
        if row.get('api') != 'getMeasurementPeakRms' or row.get('source') != 'global':
            continue
        key = row['revision']
        group = groups.setdefault(key, dict(revision=int(key), requested=row['requested'],
            depth=int(row['depth']), valid_readings=0, invalid_readings=0,
            max_peak_mb=None, over_scale_readings=0, first_peak_mb=None))
        if row.get('result') != '0' or row.get('native_peak_mb', '-') == '-':
            group['invalid_readings'] += 1
            continue
        peak = int(row['native_peak_mb'])
        if group['first_peak_mb'] is None:
            group['first_peak_mb'] = peak
        group['valid_readings'] += 1
        group['over_scale_readings'] += peak > 0
        group['max_peak_mb'] = max(peak, group['max_peak_mb'] if group['max_peak_mb'] is not None else peak)
    return list(groups.values())


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('archive', type=Path)
    args = parser.parse_args()
    verify_archive(args.archive)
    log = (args.archive / 'bassnoir-diag.log').read_bytes()
    print(json.dumps(dict(archive_verified=True, log_sha256=hashlib.sha256(log).hexdigest(),
        groups=summarize(log.decode())), indent=2))
