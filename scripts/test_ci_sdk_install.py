"""Exercise the actual workflow installer without downloading an SDK or requiring a device."""
from pathlib import Path
import re
import subprocess
import textwrap
import types
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]


class CiSdkInstallTest(unittest.TestCase):
    def test_installer_uses_exact_catalog_package_not_numeric_api(self):
        workflow = (ROOT / '.github/workflows/ci.yml').read_text()
        block = workflow.split("run: |\n", 1)[1].split('      - name:', 1)[0]
        command = textwrap.dedent(block)
        script = command.split("python3 - <<'PY'\n", 1)[1].rsplit('\nPY', 1)[0]
        # Keep this suite usable with Python 3.9 locally; CI's installer uses native tomllib.
        catalog = (ROOT / 'gradle/libs.versions.toml').read_text()
        versions = dict(re.findall(r'^(\w+) = "([^"]+)"$', catalog, re.MULTILINE))
        self.assertEqual('platforms;android-37.0', versions['compileSdkPackage'])
        tomllib = types.SimpleNamespace(loads=lambda text: {'versions': versions})
        with patch.dict('sys.modules', {'tomllib': tomllib}), patch('subprocess.run') as run:
            exec(compile(script, '<CI SDK installer>', 'exec'), {})
        run.assert_called_once_with(['sdkmanager', 'platforms;android-37.0'], check=True)

        # Package resolution failures must still fail CI rather than skip all JVM tests silently.
        with patch.dict('sys.modules', {'tomllib': tomllib}), patch(
            'subprocess.run', side_effect=subprocess.CalledProcessError(1, 'sdkmanager')
        ):
            with self.assertRaises(subprocess.CalledProcessError):
                exec(compile(script, '<CI SDK installer>', 'exec'), {})
