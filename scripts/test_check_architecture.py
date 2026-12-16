"""Regression fixtures for feature discovery; no production feature-name allowlist."""
import json
from pathlib import Path
import tempfile
import unittest
from check_architecture import check, audio_runtime_errors


class FeatureContractsTest(unittest.TestCase):
    def fixture(self, root):
        (root / 'gradle').mkdir()
        (root / 'gradle/module-boundaries.json').write_text(json.dumps({':feature:example': []}))
        module = root / 'feature/example'
        module.mkdir(parents=True)
        (module / 'build.gradle.kts').write_text('')
        feature = module / 'src/main/java/com/developersbreach/bassnoir/feature/example'
        (feature / 'di').mkdir(parents=True)
        (feature / 'di/ExampleModule.kt').write_text('import org.koin.dsl.module\n// FirstViewModel SecondViewModel')
        for name in ('First', 'Second'):
            for role in ('ViewModel', 'State', 'Event', 'StateMapper'):
                declaration = 'fun map() = Unit' if role == 'StateMapper' else f"{'sealed interface' if role == 'Event' else 'class'} {name}{role}"
                (feature / f'{name}{role}.kt').write_text(declaration)
        return feature

    def test_new_feature_with_multiple_destinations(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            self.fixture(root)
            self.assertEqual([], check(root))

    def test_missing_second_contract_and_nested_viewmodel_are_reported(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            feature = self.fixture(root)
            (feature / 'SecondEvent.kt').unlink()
            (feature / 'nested').mkdir()
            (feature / 'FirstViewModel.kt').rename(feature / 'nested/FirstViewModel.kt')
            errors = check(root)
            self.assertTrue(any('SecondEvent.kt' in error for error in errors))
            self.assertTrue(any('FirstViewModel must be at feature root' in error for error in errors))

    def test_cross_feature_and_storage_imports_are_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            feature = self.fixture(root)
            (feature / 'Bad.kt').write_text('import com.developersbreach.bassnoir.feature.home.HomeState\n'
                                           'import androidx.datastore.core.DataStore')
            errors = check(root)
            self.assertTrue(any('cross-owner import' in error for error in errors))
            self.assertTrue(any('DataStore is owned' in error for error in errors))

    def test_features_cannot_own_native_notification_publishing(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            feature = self.fixture(root)
            (feature / 'Bad.kt').write_text('import android.app.NotificationManager\n'
                                          'import androidx.core.app.NotificationCompat')
            errors = check(root)
            self.assertEqual(2, sum('native notification delivery belongs' in error for error in errors))


class AudioRuntimeBoundariesTest(unittest.TestCase):
    def test_exported_sticky_and_microphone_execution_are_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            runtime = root / 'app/src/debug/java/com/developersbreach/bassnoir/production/audio'
            runtime.mkdir(parents=True)
            (root / 'app/src/debug/AndroidManifest.xml').write_text(
                '<manifest xmlns:android="http://schemas.android.com/apk/res/android"><application>'
                '<service android:name=".production.audio.AudioProcessingService" android:exported="true"/>'
                '<receiver android:name=".production.audio.AudioStopReceiver" android:exported="true"/>'
                '</application></manifest>')
            (runtime / 'Bad.kt').write_text('import android.media.AudioRecord\n'
                                           'val restore = START_STICKY\n'
                                           'val effect = DynamicsProcessing(0, 0, config)')
            errors = audio_runtime_errors(root)
            self.assertEqual(6, len(errors))

    def test_repository_runtime_uses_private_nonsticky_execution(self):
        self.assertEqual([], audio_runtime_errors(Path(__file__).resolve().parents[1]))

    def test_native_runtime_cannot_drop_fatal_cleanup_or_swallow_crashes(self):
        import shutil
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            source = Path(__file__).resolve().parents[1]
            relative = Path('app/src/debug/java/com/developersbreach/bassnoir/production/audio')
            runtime = root / relative
            runtime.mkdir(parents=True)
            shutil.copy(source / 'app/src/debug/AndroidManifest.xml', root / 'app/src/debug/AndroidManifest.xml')
            shutil.copy(source / relative / 'SessionPlaybackBackend.kt', runtime)
            errors = audio_runtime_errors(root)
            self.assertEqual(1, len(errors))
            self.assertIn('fatal-exception cleanup', errors[0])
            (runtime / 'AudioCrashGuard.kt').write_text('// cleanup without delegation')
            errors = audio_runtime_errors(root)
            self.assertEqual(1, len(errors))
            self.assertIn('delegate the original exception', errors[0])

    def test_stop_with_task_cannot_bypass_cleanup_callback(self):
        import shutil
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            source = Path(__file__).resolve().parents[1]
            runtime = root / 'app/src/debug/java/com/developersbreach/bassnoir/production/audio'
            runtime.mkdir(parents=True)
            shutil.copy(source / 'app/src/debug/java/com/developersbreach/bassnoir/production/audio/AudioProcessingService.kt', runtime)
            manifest = (source / 'app/src/debug/AndroidManifest.xml').read_text()
            (root / 'app/src/debug/AndroidManifest.xml').write_text(manifest.replace('android:stopWithTask="false"', 'android:stopWithTask="true"'))
            errors = audio_runtime_errors(root)
            self.assertEqual(1, len(errors))
            self.assertIn('task-removal cleanup', errors[0])
