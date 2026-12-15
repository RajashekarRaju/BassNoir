#!/usr/bin/env python3
"""Supervise debug regular Home on a Pixel 6a; no audio-session broadcast is fabricated."""
import argparse
import concurrent.futures
import importlib.util
import fcntl
import tempfile
import json
from pathlib import Path
import re
import subprocess
import time

PACKAGE = 'com.developersbreach.bassnoir'
SPEC = importlib.util.spec_from_file_location('diagnostics', Path(__file__).with_name('verify-playback-level.py'))
DIAGNOSTICS = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(DIAGNOSTICS)


def chains(flinger):
    # Ignore historical local logs. Every current chain must be explained.
    return re.findall(r'^    \d+ effects for session \d+\n.*?(?=^    \d+ effects for session|^  Local log:|^Output thread|^Input thread|\Z)',
                      flinger, re.M | re.S)


def native_identity(policy, flinger, media, uid):
    blocks = re.findall(r'^      package=com.spotify.music\n(.*?)(?=^    \S|\Z)', media, re.M | re.S)
    if len(blocks) != 1 or 'active=true' not in blocks[0] or 'state=PLAYING(3)' not in blocks[0]:
        raise ValueError('Spotify must have exactly one active local PLAYING media session')
    metadata = re.search(r'^      metadata: .*description=(.+)$', blocks[0], re.M)
    if not metadata or 'volumeType=LOCAL' not in blocks[0]:
        raise ValueError('Missing local Spotify track metadata')
    clients = re.findall(r'^      \d+\. Port ID: (\d+); Session ID: (\d+); uid (\d+); State: Active$', policy, re.M)
    if len(clients) != 1 or int(clients[0][2]) != uid or int(clients[0][1]) <= 0:
        raise ValueError('Ambiguous native playback clients or wrong owner')
    port, session, _ = clients[0]
    tracks = []
    for block in re.findall(r'^  \d+ Tracks of which \d+ are active\n(.*?)(?=^  \d+ Effect Chains)', flinger, re.M | re.S):
        tracks += re.findall(r'^\s*(\d+)\s+yes\s+(\d+)/\s*(\d+)\s+(\d+)\s+(\d+)\s+A\s+(.+)$', block, re.M)
    if len(tracks) != 1 or tracks[0][2:5] != (str(uid), session, port):
        raise ValueError('AudioFlinger active track differs from policy session/port/UID')
    # Bind authorization to the live native track, not just the reusable session number.
    return (int(session), int(port), int(tracks[0][0])), metadata[1]


def verify_chains(flinger, phase, session, pid):
    device_effects = re.search(r'^Device Effects:\n(.*?)(?=^Sound Dose:|\Z)', flinger, re.M | re.S)
    if device_effects and device_effects[1].strip():
        raise ValueError('Device effects are present or their inventory is uncertain')
    current = chains(flinger)
    counts = [int(n) for n in re.findall(r'^\s*(\d+) Effect Chains\s*$', flinger, re.M)]
    if not counts or sum(counts) != len(current):
        raise ValueError('Unrecognized effect chain inventory')
    if phase in ('preflight', 'cleanup'):
        if current:
            raise ValueError('Effect chain is not empty; attachment/cleanup refused')
        return
    if len(current) != 2:
        raise ValueError('Expected only owned DynamicsProcessing and mix monitor chains')
    sessions = [int(re.search(r'session\s+(\d+)', c)[1]) for c in current]
    if set(sessions) != {0, session}:
        raise ValueError('Duplicate or missing target/mix chain')
    for chain in current:
        match = re.search(r'session\s+(\d+)', chain, re.I)
        if not match:
            raise ValueError('Missing chain session')
        sid = int(match[1])
        name = 'Dynamics Processing' if sid == session else 'Visualizer' if sid == 0 else None
        if name is None or not re.search(r'^\s*- name: ' + re.escape(name) + r'$', chain, re.M):
            raise ValueError('Unexpected effect in chain')
        effects = re.findall(r'^\s+Effect ID \d+:$', chain, re.M)
        if len(effects) != 1:
            raise ValueError('Conflicting or unrecognized native effects')
        # Effect client table includes PID, priority, control and lock status.
        if not re.search(r'^\s*' + str(pid) + r'\s+0\s+yes\s+yes\s+', chain, re.M) or '1 Clients:' not in chain:
            raise ValueError('Effect client owner differs from Bass Noir')


def prepare_meter(shell, phase):
    # --arm authorizes this actual output-mix meter. Reinstall resets its runtime grant;
    # never cache the startup grant across attachment attempts, or grant during cleanup.
    if phase == 'preflight':
        shell('pm', 'grant', PACKAGE, 'android.permission.RECORD_AUDIO')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--serial', required=True)
    parser.add_argument('--route', required=True, choices=['speaker', 'a2dp'])
    parser.add_argument('--arm', required=True, action='store_true', help='authorize Home taps within this verified session')
    parser.add_argument('--evidence', type=Path, required=True)
    args = parser.parse_args()
    args.evidence.mkdir(parents=True, exist_ok=False)
    lock = open(Path(tempfile.gettempdir()) / ('bass-spotify-' + re.sub(r'[^a-zA-Z0-9]', '_', args.serial) + '.lock'), 'w')
    try:
        fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
    except BlockingIOError:
        raise SystemExit('A Spotify Home supervisor is already running for this device')
    adb = ['adb', '-s', args.serial]

    def shell(*parts, data=None):
        return subprocess.check_output(adb + ['shell', *parts], input=data, text=True, timeout=5, stderr=subprocess.DEVNULL)

    def read(name):
        return shell('run-as', PACKAGE, 'cat', 'files/spotify-home/' + name)

    def write_response(response):
        shell('run-as', PACKAGE, 'sh', '-c',
              "'cat > files/spotify-home/response.tmp && mv files/spotify-home/response.tmp files/spotify-home/response.json'",
              data=json.dumps(response))

    uid_text = shell('cmd', 'package', 'list', 'packages', '-U', 'com.spotify.music')
    uid = int(re.search(r'^package:com.spotify.music uid:(\d+)$', uid_text, re.M)[1])
    shell('am', 'start', '-n', PACKAGE + '/.MainActivity')
    # This is a real output-mix meter, not microphone capture or compatibility simulation.
    prepare_meter(shell, 'preflight')
    identity = None
    last_nonce = None
    saved_active = False
    print(f'Required output: {args.route}. Media volume and mute do not gate authorization. '
          'Live headroom checks remain independent.', flush=True)
    print('Supervisor ready. First Awaken verifies and pins the live Spotify native track.', flush=True)
    print('Each Awaken tap authorizes fresh preflight; Dormant must finish cleanup before reattachment.', flush=True)
    with concurrent.futures.ThreadPoolExecutor(max_workers=5) as pool:
        while True:
            try:
                challenge = json.loads(read('request.json'))
            except (subprocess.SubprocessError, json.JSONDecodeError):
                time.sleep(.1)
                continue
            nonce = challenge['nonce']
            if nonce == last_nonce:
                time.sleep(.05)
                continue
            last_nonce = nonce
            phase = challenge['phase']
            response = dict(nonce=nonce, ok=False, session=challenge['session'])
            snapshots = {}
            try:
                prepare_meter(shell, phase)
                jobs = {key: pool.submit(shell, *command) for key, command in {
                    'audio': ('dumpsys', 'audio'), 'policy': ('dumpsys', 'media.audio_policy'),
                    'media': ('dumpsys', 'media_session'),
                }.items()}
                snapshots = {key: job.result() for key, job in jobs.items()}
                # Flinger is read last, immediately before returning the single-use authorization.
                snapshots['flinger'] = shell('dumpsys', 'media.audio_flinger')
                if phase != 'cleanup':
                    route_evidence = DIAGNOSTICS.verify_route(snapshots['audio'], snapshots['policy'], args.route)
                    expected_device = 'AUDIO_DEVICE_OUT_SPEAKER' if args.route == 'speaker' else 'AUDIO_DEVICE_OUT_BLUETOOTH_A2DP'
                    live_threads = [b for b in snapshots['flinger'].split('Output thread ')[1:]
                                    if re.search(r'^\s*\d+\s+yes\s+\d+/\s*' + str(uid) + r'\s+',
                                                 b.split('  Local log:')[0], re.M)]
                    if len(live_threads) != 1 or not re.search(r'^  Output devices: .+\(' + expected_device + r'\)$', live_threads[0], re.M):
                        raise ValueError('Actual Spotify output thread route differs from authorization')
                    live, title = native_identity(snapshots['policy'], snapshots['flinger'], snapshots['media'], uid)
                    if identity is None:
                        identity = live
                        print('Verified session/port/track:', live, 'Playing:', title, flush=True)
                    if live != identity:
                        raise ValueError('Native Spotify track/session changed; restart supervisor for new authorization')
                    if phase == 'active' and challenge['session'] != live[0]:
                        raise ValueError('Attached session differs from native session')
                pid = int(shell('pidof', PACKAGE).strip())
                target = identity[0] if identity else challenge['session']
                verify_chains(snapshots['flinger'], phase, target, pid)
                response.update(ok=True, session=target)
                if phase != 'cleanup':
                    response.update(route_evidence)
            except (ValueError, subprocess.SubprocessError, TypeError) as error:
                response['reason'] = str(error)
                print('Rejected', phase, str(error), flush=True)
            if phase != 'active' or not response['ok'] or not saved_active:
                if phase == 'active' and response['ok']:
                    saved_active = True
                stamp = str(time.time_ns()) + '-' + phase
                (args.evidence / (stamp + '.json')).write_text(json.dumps(response, indent=2))
                for name, content in snapshots.items():
                    (args.evidence / (stamp + '-' + name + '.txt')).write_text(content)
                print(phase, 'verified' if response['ok'] else 'rejected', flush=True)
            try:
                if json.loads(read('request.json')).get('nonce') == nonce:
                    write_response(response)
            except (subprocess.SubprocessError, json.JSONDecodeError):
                print('Challenge expired or ADB disconnected; native watchdog remains authoritative.', flush=True)


if __name__ == '__main__':
    try:
        main()
    except KeyboardInterrupt:
        print('\nSupervisor stopped. Active Home run will stop when its host verification expires.')
