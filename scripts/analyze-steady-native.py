#!/usr/bin/env python3
"""Analyze settled fixture checkpoints; native RMS is broadband, not a loudness meter."""
import argparse
import hashlib
import json
import math
from pathlib import Path
import re
import statistics


def steady_windows(log):
    rows = [dict(re.findall(r'(\w+)=("[^"]*"|\S+)', line)) for line in log.splitlines()]
    checkpoints = [r for r in rows if r.get('event') == 'EXTERNAL_ATTACHMENT_CHECKPOINT']
    output = []
    for checkpoint in checkpoints:
        end = int(checkpoint['ts_ms'])
        readings = [r for r in rows if r.get('api') == 'getMeasurementPeakRms'
                    and r.get('source') == 'global'
                    and r.get('external_run_id') == checkpoint.get('external_run_id')
                    and r.get('revision') == checkpoint['revision']
                    and r.get('meter_revision') == checkpoint['revision']
                    and end - 3000 <= int(r['ts_ms']) <= end]
        valid = [r for r in readings if r.get('result') == '0'
                 and r.get('native_rms_dbfs', '-') != '-'
                 and r.get('native_peak_dbfs', '-') != '-'
                 and math.isfinite(float(r['native_rms_dbfs']))
                 and math.isfinite(float(r['native_peak_dbfs']))
                 and float(r['native_rms_dbfs']) > -96]
        if (len(valid) < 2 or int(valid[-1]['ts_ms']) - int(valid[0]['ts_ms']) < 1000
                or end - int(valid[-1]['ts_ms']) > 1500):
            raise ValueError('Insufficient fresh native RMS readings at checkpoint ' + checkpoint['checkpoint'])
        rms = [float(r['native_rms_dbfs']) for r in valid]
        if max(rms) - min(rms) > .20:
            raise ValueError('Unstable RMS window at checkpoint ' + checkpoint['checkpoint'])
        output.append(dict(checkpoint=int(checkpoint['checkpoint']), revision=int(checkpoint['revision']),
            end_unix_ms=end,
            depth=int(checkpoint['depth']), awakened=checkpoint['awakened'] == 'true',
            rms_dbfs=statistics.median(rms), rms_span_db=max(rms)-min(rms),
            max_logged_peak_dbfs=max(float(r['native_peak_dbfs']) for r in valid),
            logged_valid_readings=len(valid), logged_invalid_readings=len(readings)-len(valid),
            max_native_poll_gap_ms=max(int(r.get('max_poll_gap_ms', '0')) for r in valid),
            fft=checkpoint.get('global_fft')))
    return output


def verify_sequence(windows, experiment):
    if experiment.startswith('quiet-profile-'):
        expected = [(False, 0), (True, 0), (True, 50), (True, 100),
                    (True, 50), (True, 0), (False, 0)]
    elif experiment.startswith('quiet-calibration-'):
        expected = [(False, 0), (True, 0), (False, 0)]
    elif experiment.startswith('quiet-capture-'):
        expected = [(False, 0), (True, 0), (True, 100), (True, 0), (False, 0)]
    else:
        raise ValueError('Undeclared steady-state experiment')
    actual = [(w['awakened'], w['depth']) for w in windows]
    if actual != expected or [w['checkpoint'] for w in windows] != list(range(1, len(expected)+1)):
        raise ValueError('Requested parameter sequence was not completed: ' + str(actual))


def verify_isolation(rows, end):
    playback = [r for r in rows if r.get('event') == 'EXTERNAL_PLAYBACK_CHANGED'
                and int(r['ts_ms']) <= end]
    prior = [r for r in playback if int(r['ts_ms']) < end - 3000]
    relevant = prior[-1:] + [r for r in playback if int(r['ts_ms']) >= end - 3000]
    if any(int(r.get('active_count', '0')) > 1 for r in relevant):
        raise ValueError('Concurrent playback in measurement window')


def analyze(root):
    for line in (root / 'SHA256SUMS').read_text().splitlines():
        digest, name = line.split('  ', 1)
        path = (root / name).resolve()
        if not path.is_relative_to(root.resolve()) or hashlib.sha256(path.read_bytes()).hexdigest() != digest:
            raise ValueError('Archive checksum/path mismatch: ' + name)
    metadata = json.loads((root/'run.json').read_text())
    if (metadata['completion_status'] != 'completed' or metadata['resources_released'] is not True
            or metadata['collector_errors'] or not re.fullmatch('[0-9a-f]{64}', metadata.get('apk_sha256') or '')
            or metadata['apk_sha256'] != metadata['installed_apk_sha256']):
        raise ValueError('Incomplete run or unverified installed app artifact')
    before, after = metadata['media_volume_before'], metadata['media_volume_after']
    if before['Devices'] != 'speaker(2)' or after['Devices'] != before['Devices'] or before['streamVolume'] != after['streamVolume']:
        raise ValueError('Changed or unsupported operating condition')
    log = (root/'bassnoir-diag.log').read_text()
    rows = [dict(re.findall(r'(\w+)=("[^"]*"|\S+)', line)) for line in log.splitlines()]
    start = next(r for r in rows if r.get('event') == 'EXTERNAL_ATTACHMENT_START')
    profile = start['profile']
    attenuation = {'REFERENCE': 0, 'PARTIAL_MINUS_3': -3, 'FULL_MINUS_6': -6}[profile]
    windows = steady_windows(log)
    if not windows:
        raise ValueError('No measurement checkpoints')
    verify_sequence(windows, metadata['experiment'])
    for window in windows:
        window['rms_delta_db'] = window['rms_dbfs'] - windows[0]['rms_dbfs']
        verify_isolation(rows, window['end_unix_ms'])
        if window['awakened']:
            latest = {}
            for row in rows:
                if (row.get('event') == 'EFFECT_READBACK' and 'channel' in row and row.get('external_run_id') == metadata['run_id']
                        and int(row['ts_ms']) <= window['end_unix_ms']):
                    latest[row['channel']] = row
            for channel in ('0', '1'):
                row = latest.get(channel, {})
                if (row.get('validation') != 'match' or row.get('enabled') != 'true'
                        or row.get('control') != 'true' or int(row.get('applied_depth', '-1')) != window['depth']
                        or not math.isfinite(float(row.get('input_gain_db', 'nan')))
                        or abs(float(row.get('input_gain_db', 'nan')) - attenuation * window['depth']/100) > .05
                        or row.get('discrepancies_field_expected_actual') != '[]'):
                    raise ValueError('Unverified native channel configuration')
            window['native_channels_verified'] = 2
    return dict(run_id=metadata['run_id'], experiment=metadata['experiment'],
        profile=profile, signal=start['signal'],
        applied_media_index=int(before['streamVolume']), archive_verified=True, windows=windows,
        limitation='Logged broadband RMS windows; single-tone transfer only when source and isolation are separately verified. Peak readout is quantized; no transient ceiling or loudness claim.')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('archive', type=Path)
    print(json.dumps(analyze(parser.parse_args().archive), indent=2))
