from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from check_repository import check


class RepositoryCheckTest(unittest.TestCase):
    def test_generated_outputs_and_private_configuration_are_rejected(self):
        with TemporaryDirectory() as directory:
            paths = ["app/build/output.apk", "scripts/__pycache__/x.pyc", "local.properties",
                     "work/capture.png", ".idea/workspace.xml", "output.aab"]
            self.assertEqual(len(check(Path(directory), paths)), len(paths))

    def test_wrapper_and_diagnostic_sources_are_retained(self):
        with TemporaryDirectory() as directory:
            self.assertEqual(check(Path(directory), ["gradle/wrapper/gradle-wrapper.jar",
                                                    "scripts/spotify-home.py"]), [])

    def test_links_resolve_relative_to_document_with_encoding_and_fragment(self):
        with TemporaryDirectory() as directory:
            root = Path(directory)
            (root / "docs").mkdir()
            (root / "source file.kt").touch()
            (root / "docs/guide.md").write_text("[source](../source%20file.kt#section)\n")
            self.assertEqual(check(root, ["docs/guide.md"]), [])

    def test_missing_link_fails_but_external_anchors_and_fenced_examples_are_ignored(self):
        with TemporaryDirectory() as directory:
            root = Path(directory)
            (root / "README.md").write_text(
                '[web](https://example.com/a) [anchor](#here)\n'
                '```md\n[example](missing-example.md)\n```\n[broken](missing.md)\n',
            )
            errors = check(root, ["README.md"])
            self.assertEqual(len(errors), 1)
            self.assertIn("Missing local link: missing.md", errors[0])

    def test_host_paths_and_ignored_archives_cannot_be_required_links(self):
        with TemporaryDirectory() as directory:
            root = Path(directory)
            (root / "work").mkdir()
            (root / "work/evidence.md").touch()
            (root / "README.md").write_text('[local](work/evidence.md) [host](../outside.md)\n')
            errors = check(root, ["README.md"])
            self.assertEqual(len(errors), 2)
            self.assertIn("local archive", errors[0])
            self.assertIn("leaves repository", errors[1])
