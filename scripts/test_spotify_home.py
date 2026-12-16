import importlib.util
from pathlib import Path
import unittest
import subprocess
import sys

SPEC = importlib.util.spec_from_file_location('spotify_home', Path(__file__).with_name('spotify-home.py'))
HOME = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(HOME)


def chain(session, name, pid=123):
    return f'''    1 effects for session {session}
        Effect ID 12:
            - name: {name}
            1 Clients:
                Pid Priority Ctrl Locked client server
                {pid} 0 yes yes 0 0
        Effect ID 12 HAL dump:
'''


class SpotifyHomeTest(unittest.TestCase):
    policy = '-STRATEGY_MEDIA (id: 0)\n      Selected Device: {AUDIO_DEVICE_OUT_SPEAKER, @:}'

    def test_reinstall_permission_reset_is_repaired_for_each_preflight(self):
        device = {'granted': False}
        commands = []

        def shell(*parts):
            commands.append(parts)
            device['granted'] = True

        HOME.prepare_meter(shell, 'preflight')
        self.assertTrue(device['granted'])
        device['granted'] = False  # Reinstall while the same host supervisor remains running.
        HOME.prepare_meter(shell, 'preflight')
        self.assertTrue(device['granted'])
        self.assertEqual([('pm', 'grant', HOME.PACKAGE, 'android.permission.RECORD_AUDIO')] * 2, commands)

    def test_monitor_access_is_never_changed_by_active_or_cleanup_checks(self):
        def shell(*parts):
            self.fail('Only an explicitly armed attachment preflight may prepare the meter')

        HOME.prepare_meter(shell, 'active')
        HOME.prepare_meter(shell, 'cleanup')

    def test_failed_meter_preparation_propagates_to_preflight_rejection(self):
        def shell(*parts):
            raise subprocess.CalledProcessError(1, parts)

        with self.assertRaises(subprocess.CalledProcessError):
            HOME.prepare_meter(shell, 'preflight')

    def test_home_route_verification_accepts_every_volume_and_mute(self):
        for level in range(26):
            for muted in ('true', 'false'):
                audio = (f'- STREAM_MUSIC:\n   Muted: {muted}\n   Muted Internally: {muted}\n'
                         f'   streamVolume:{level}\n   Devices: speaker(2)\n- STREAM_ALARM:\n')
                self.assertEqual('speaker', HOME.DIAGNOSTICS.verify_route(audio, self.policy, 'speaker')['route'])

    def test_missing_or_changing_volume_evidence_does_not_gate_home(self):
        audio = '- STREAM_MUSIC:\n   Devices: speaker(2)\n'
        self.assertEqual('speaker', HOME.DIAGNOSTICS.verify_route(audio, self.policy, 'speaker')['route'])
        # Volume diagnostics may be absent or inconsistent while Android updates them.
        audio += '   streamVolume:0\n   streamVolume:25\n   Muted: true\n'
        self.assertEqual('speaker', HOME.DIAGNOSTICS.verify_route(audio, self.policy, 'speaker')['route'])

    def test_volume_independence_retains_both_route_checks(self):
        audio = '- STREAM_MUSIC:\n   Devices: speaker(2)\n'
        for a, p, route in ((audio, self.policy, 'a2dp'), (audio, '', 'speaker'),
                            ('', self.policy, 'speaker'),
                            (audio.replace('speaker(2)', 'bt_a2dp(80)'), self.policy, 'speaker'),
                            (audio, self.policy.replace('AUDIO_DEVICE_OUT_SPEAKER',
                                                        'AUDIO_DEVICE_OUT_BLUETOOTH_A2DP'), 'speaker')):
            with self.assertRaises(ValueError):
                HOME.DIAGNOSTICS.verify_route(a, p, route)

    def test_home_preparation_has_no_volume_authorization_arguments(self):
        script = str(Path(__file__).with_name('spotify-home.py'))
        result = subprocess.run([sys.executable, '-B', script, '--help'], capture_output=True, text=True, check=True)
        self.assertIn('--arm', result.stdout)
        self.assertNotIn('--level', result.stdout)
        self.assertNotIn('--max-level', result.stdout)

    def test_empty_inventory_required_for_each_attachment_and_cleanup(self):
        HOME.verify_chains('  0 Effect Chains\n  Local log:\n', 'preflight', 17, 123)
        with self.assertRaises(ValueError):
            HOME.verify_chains('  0 Effect Chains\nDevice Effects:\n  Unknown effect\nSound Dose:\n', 'preflight', 17, 123)
        for phase in ('preflight', 'cleanup'):
            with self.assertRaises(ValueError):
                HOME.verify_chains('  1 Effect Chains\n' + chain(17, 'Dynamics Processing'), phase, 17, 123)

    def test_active_inventory_requires_owned_target_and_monitor_only(self):
        good = '  2 Effect Chains\n' + chain(17, 'Dynamics Processing') + chain(0, 'Visualizer')
        HOME.verify_chains(good, 'active', 17, 123)
        for bad in (good.replace('123 0 yes yes', '456 0 yes yes'),
                    good.replace('123 0 yes yes', '123 0 no yes'),
                    good.replace('1 Clients:', '2 Clients:'),
                    good.replace('session 17', 'session 18'),
                    good.replace('Dynamics Processing', 'Equalizer'),
                    good.replace('2 Effect Chains', '3 Effect Chains'),
                    '  2 Effect Chains\n' + chain(17, 'Dynamics Processing') * 2):
            with self.assertRaises(ValueError):
                HOME.verify_chains(bad, 'active', 17, 123)

    def test_track_must_match_policy_uid_session_and_port(self):
        policy = '      1. Port ID: 8; Session ID: 17; uid 42; State: Active\n'
        flinger = '''  1 Tracks of which 1 are active
    Type Id Active Client(pid/uid) Session Port Id
       9 yes 111/ 42 17 8 A 0x000
  0 Effect Chains
'''
        media = '''      package=com.spotify.music
      active=true
      state=PlaybackState {state=PLAYING(3)}
      volumeType=LOCAL
      metadata: size=1, description=Test track
'''
        self.assertEqual(((17, 8, 9), 'Test track'), HOME.native_identity(policy, flinger, media, 42))
        for bad_policy in (policy + policy, policy.replace('uid 42', 'uid 43'), policy.replace('ID: 17', 'ID: 18')):
            with self.assertRaises(ValueError):
                HOME.native_identity(bad_policy, flinger, media, 42)
        with self.assertRaises(ValueError):
            HOME.native_identity(policy, flinger, media.replace('PLAYING(3)', 'PAUSED(2)'), 42)
