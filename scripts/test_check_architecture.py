"""Regression fixtures for feature discovery; no production feature-name allowlist."""
import json
from pathlib import Path
import tempfile
import unittest
from check_architecture import check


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
