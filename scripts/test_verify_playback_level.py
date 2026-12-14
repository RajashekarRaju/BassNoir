import importlib.util
from pathlib import Path
import unittest

spec = importlib.util.spec_from_file_location('gate', Path(__file__).with_name('verify-playback-level.py'))
gate = importlib.util.module_from_spec(spec)
spec.loader.exec_module(gate)


class PlaybackGateTest(unittest.TestCase):
    audio = '- STREAM_MUSIC:\n   Muted: false\n   streamVolume:14\n   Devices: speaker(2)\n- STREAM_ALARM:\n'
    policy = '-STRATEGY_MEDIA (id: 0)\n      Selected Device: {AUDIO_DEVICE_OUT_SPEAKER, @:}'
    query = 'volume is 14 in range [0..25]'

    def test_verified(self):
        self.assertEqual(14, gate.verify(self.audio,self.policy,self.query,'speaker',14)['applied_level'])

    def test_mismatch_or_unavailable_aborts(self):
        for a,p,q,r,n in [(self.audio,self.policy,self.query,'speaker',8),
                          (self.audio,self.policy,self.query,'a2dp',14),
                          (self.audio,self.policy,'volume is 13 in range','speaker',14),
                          (self.audio,'',self.query,'speaker',14),
                          (self.audio.replace('Muted: false',''),self.policy,self.query,'speaker',14),
                          (self.audio.replace('Muted: false','Muted: true'),self.policy,self.query,'speaker',14)]:
            with self.assertRaises(ValueError): gate.verify(a,p,q,r,n)

    def test_volume_rejection_explains_expected_actual_and_home_recovery(self):
        audio = self.audio.replace('streamVolume:14', 'streamVolume:10')
        query = self.query.replace('volume is 14', 'volume is 10')
        with self.assertRaises(ValueError) as result:
            gate.verify(audio, self.policy, query, 'speaker', 2)
        message = str(result.exception)
        self.assertIn('expected media index 2', message)
        self.assertIn('AudioService reports 10', message)
        self.assertIn('media-session query reports 10', message)
        self.assertIn('return Home to Dormant and tap Awaken again', message)
