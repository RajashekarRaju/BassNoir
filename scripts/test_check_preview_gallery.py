import unittest

from check_preview_gallery import check

SOURCE = """
internal enum class PreviewGalleryCase(
    val stateId: String,
    val group: String,
) {
    Depth25(
        "depth_25",
        "02 Depth",
    ),
}

@Preview(
    name = "depth_25",
    group = "02 Depth",
    widthDp = 390,
    heightDp = 300,
)
@Composable
private fun Depth25Gallery() {
    PreviewGalleryContent(
        case = PreviewGalleryCase.Depth25,
    )
}
"""


class PreviewGalleryCheckTest(unittest.TestCase):
    def test_wrapped_preview_and_catalogue_match(self):
        self.assertEqual(check(SOURCE, {"depth_25"}), 1)

    def test_wrong_viewport_fails(self):
        with self.assertRaisesRegex(ValueError, "Incorrect viewport"):
            check(SOURCE.replace("heightDp = 300", "heightDp = 844"), {"depth_25"})

    def test_unknown_state_fails(self):
        with self.assertRaisesRegex(ValueError, "Unknown state ID"):
            check(SOURCE, {"depth_0"})
