"""Native inventory parsing must distinguish an enabled orphan from a clean result."""
import runpy
import unittest
from pathlib import Path

inventory = runpy.run_path(str(Path(__file__).with_name('verify-audio-lifecycle.py')))['native_inventory']


class NativeInventoryTest(unittest.TestCase):
    def test_enabled_zero_client_effect_is_still_processing_evidence(self):
        native = '''  1 Effect Chains
    1 effects for session 42
        Effect ID 123:
            Session State Registered Internal Enabled Suspended:
            42   003   n          y        y       n
            Descriptor:
            - UUID: example
            - TYPE: example
            - apiVersion: 00000000
            - flags: 00000050
            - name: Dynamics Processing
            - implementor: example
            0 Clients:
'''
        result = inventory(native)
        self.assertEqual([1], result['effect_chain_counts'])
        self.assertEqual(42, result['dynamics'][0]['session'])
        self.assertEqual(123, result['dynamics'][0]['effect_id'])
        self.assertIs(True, result['dynamics'][0]['enabled'])
        self.assertTrue(any('0 Clients' in line for line in result['dynamics'][0]['native_lines']))
        self.assertIs(False, inventory(native.replace('y       n', 'n       n'))['dynamics'][0]['enabled'])

    def test_missing_flags_are_unknown_and_empty_inventory_has_no_effect(self):
        self.assertEqual({'effect_chain_counts': [0], 'dynamics': []}, inventory('  0 Effect Chains'))
        unknown = inventory('    1 effects for session 43\n        - name: Dynamics Processing')
        self.assertIsNone(unknown['dynamics'][0]['enabled'])
