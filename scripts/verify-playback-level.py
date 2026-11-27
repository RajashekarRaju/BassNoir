#!/usr/bin/env python3
"""Fail closed before a lab playback action; never set volume here."""
import argparse
import json
from pathlib import Path
import re
import subprocess
import time


def verify(audio, policy, volume, route, level):
    music = re.search(r'^- STREAM_MUSIC:\n(.*?)(?=\n- STREAM_|\Z)', audio, re.M | re.S)
    if not music:
        raise ValueError('Missing media stream')
    block = music.group(1)
    applied = re.search(r'^\s+streamVolume:(\d+)\s*$', block, re.M)
    query = re.search(r'volume is (\d+) in range', volume)
    devices = re.search(r'^\s+Devices: (.+)$', block, re.M)
    selected = re.search(r'-STRATEGY_MEDIA \(id: \d+\)\s+Selected Device: \{([^,}]+)', policy)
    names = {'speaker': ('speaker(2)', 'AUDIO_DEVICE_OUT_SPEAKER'),
             'a2dp': ('bt_a2dp(80)', 'AUDIO_DEVICE_OUT_BLUETOOTH_A2DP')}
    expected_audio, expected_policy = names[route]
    if not all((applied, query, devices, selected)):
        raise ValueError('Missing independent route/volume evidence')
    if int(applied[1]) != level or int(query[1]) != level:
        raise ValueError('Applied volume differs from authorization')
    if devices[1].strip() != expected_audio or selected[1] != expected_policy:
        raise ValueError('Applied route differs from authorization')
    if not re.search(r'^\s+Muted: false\s*$', block, re.M) or 'Muted Internally: true' in block:
        raise ValueError('Media unmuted state is not verified')
    return {'route': route, 'applied_level': level, 'verified_at_unix_ms': int(time.time()*1000)}


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--serial', required=True)
    p.add_argument('--route', choices=['speaker', 'a2dp'], required=True)
    p.add_argument('--level', type=int, required=True)
    p.add_argument('--evidence', type=Path, required=True)
    p.add_argument('--tap', type=int, nargs=2)
    a = p.parse_args()
    a.evidence.mkdir(parents=True, exist_ok=False)
    def shell(*args):
        return subprocess.check_output(['adb', '-s', a.serial, 'shell', *args], text=True, timeout=12)
    readings = {}
    try:
        for key, args in [('audio', ('dumpsys','audio')), ('policy', ('dumpsys','media.audio_policy')),
                          ('volume', ('cmd','media_session','volume','--stream','3','--get'))]:
            readings[key] = shell(*args)
            (a.evidence / (key+'.txt')).write_text(readings[key])
        result = verify(**readings, route=a.route, level=a.level)
        result['status'] = 'verified'
        (a.evidence/'verification.json').write_text(json.dumps(result, indent=2)+'\n')
        if a.tap:
            shell('input','tap',*map(str,a.tap))
        print(json.dumps(result))
    except (ValueError, subprocess.SubprocessError) as e:
        (a.evidence/'verification.json').write_text(json.dumps({'status':'aborted','error':str(e)})+'\n')
        raise SystemExit('Playback initiation aborted: '+str(e))


if __name__ == '__main__':
    main()
