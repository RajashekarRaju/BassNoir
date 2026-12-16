import importlib.util
from pathlib import Path
import unittest

spec = importlib.util.spec_from_file_location('peaks', Path(__file__).with_name('analyze-native-peaks.py'))
peaks = importlib.util.module_from_spec(spec)
spec.loader.exec_module(peaks)

class NativePeaksTest(unittest.TestCase):
    def test_revisions_invalid_and_over_scale_readings(self):
        def row(revision, peak, result=0):
            return f'api=getMeasurementPeakRms source=global revision={revision} requested=true depth=50 result={result} native_peak_mb={peak}'
        groups = peaks.summarize('\n'.join([row(1, -20), row(1, 0), row(1, 175), row(1, '-', -1), row(2, -34)]))
        self.assertEqual((3, 1, 175, 1), tuple(groups[0][k] for k in ('valid_readings', 'invalid_readings', 'max_peak_mb', 'over_scale_readings')))
        self.assertEqual(-34, groups[1]['max_peak_mb'])
