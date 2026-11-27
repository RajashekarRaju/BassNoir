import importlib.util
from pathlib import Path
import unittest

spec = importlib.util.spec_from_file_location('steady', Path(__file__).with_name('analyze-steady-native.py'))
steady = importlib.util.module_from_spec(spec)
spec.loader.exec_module(steady)


class SteadyNativeTest(unittest.TestCase):
    checkpoint = 'event=EXTERNAL_ATTACHMENT_CHECKPOINT external_run_id=x ts_ms=5000 checkpoint=1 revision=7 depth=100 awakened=true global_fft=below_resolution'

    def reading(self, t, revision=7, meter_revision=7, result=0, rms=-85.03):
        return f'api=getMeasurementPeakRms source=global external_run_id=x ts_ms={t} revision={revision} meter_revision={meter_revision} result={result} native_rms_dbfs={rms} native_peak_dbfs=-84.28 max_poll_gap_ms=75'

    def test_unresolved_fft_does_not_invalidate_calibrated_rms(self):
        log = '\n'.join([self.reading(2500), self.reading(4500), self.checkpoint])
        result = steady.steady_windows(log)[0]
        self.assertEqual(-85.03, result['rms_dbfs'])
        self.assertEqual('below_resolution', result['fft'])

    def test_stale_unavailable_and_old_revision_are_rejected(self):
        for readings in [[self.reading(0),self.reading(1000)],
                         [self.reading(2500,result=-1),self.reading(4500,result=-1)],
                         [self.reading(2500,meter_revision=6),self.reading(4500,meter_revision=6)]]:
            with self.assertRaises(ValueError): steady.steady_windows('\n'.join(readings+[self.checkpoint]))

    def test_unstable_window_is_not_a_steady_transfer_result(self):
        with self.assertRaises(ValueError):
            steady.steady_windows('\n'.join([self.reading(2500),self.reading(4500,rms=-84),self.checkpoint]))

    def test_completed_run_with_missed_depth_change_is_rejected(self):
        sequence = [(False,0),(True,0),(True,50),(True,100),(True,50),(True,0),(False,0)]
        windows = [dict(checkpoint=i+1, awakened=a, depth=d) for i,(a,d) in enumerate(sequence)]
        steady.verify_sequence(windows, 'quiet-profile-MID_1000-PARTIAL_MINUS_3-0.05-10')
        windows[2]['depth'] = 0
        with self.assertRaisesRegex(ValueError, 'sequence'):
            steady.verify_sequence(windows, 'quiet-profile-MID_1000-PARTIAL_MINUS_3-0.05-10')

    def test_prior_concurrent_playback_remains_relevant_until_cleared(self):
        rows = [dict(event='EXTERNAL_PLAYBACK_CHANGED', ts_ms='1000', active_count='2')]
        with self.assertRaisesRegex(ValueError, 'Concurrent'):
            steady.verify_isolation(rows, 10000)
        rows.append(dict(event='EXTERNAL_PLAYBACK_CHANGED', ts_ms='2000', active_count='1'))
        steady.verify_isolation(rows, 10000)
        rows.append(dict(event='EXTERNAL_PLAYBACK_CHANGED', ts_ms='9000', active_count='2'))
        with self.assertRaisesRegex(ValueError, 'Concurrent'):
            steady.verify_isolation(rows, 10000)
