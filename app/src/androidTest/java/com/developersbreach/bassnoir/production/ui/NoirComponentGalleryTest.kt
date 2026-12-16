package com.developersbreach.bassnoir.production.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.developersbreach.bassnoir.preview.NoirActionsPreview
import com.developersbreach.bassnoir.preview.NoirFeedbackPreview
import com.developersbreach.bassnoir.preview.NoirInteractionPreview
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NoirComponentGalleryTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun rendersSwitchAndButtonStatesAndSwitchIsOperable() {
        compose.runOnUiThread { compose.activity.enableEdgeToEdge() }
        compose.setContent { NoirActionsPreview() }
        val switch = compose.onNodeWithContentDescription("Example switch")
        switch.assertIsOn()
        compose.onNodeWithContentDescription("Off switch").assertIsOff()
        compose.onNodeWithContentDescription("Disabled switch").assertIsOn().assertIsNotEnabled()
        val loadingButton = compose
            .onNodeWithText("Loading")
            .assertIsNotEnabled()
            .fetchSemanticsNode()
            .boundsInRoot
        val label = compose.onNodeWithText("Loading", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val progress = SemanticsMatcher.expectValue(
            SemanticsProperties.ProgressBarRangeInfo,
            ProgressBarRangeInfo.Indeterminate,
        )
        val ring = compose
            .onNode(progress, useUnmergedTree = true)
            .fetchSemanticsNode()
            .boundsInRoot
        assertTrue("The progress ring should follow the loading label", ring.left > label.right)
        assertTrue("The trailing accent needs room beside the ring", loadingButton.right - ring.right >= ring.width)
        capture(name = "actions")
        switch.performClick()
        switch.assertIsOff()
    }

    @Test
    fun rendersFeedbackAndDialogOpensAndCloses() {
        compose.runOnUiThread { compose.activity.enableEdgeToEdge() }
        compose.setContent { NoirFeedbackPreview() }
        capture(name = "feedback")
        compose.onNodeWithText("Example dialog").performClick()
        capture(name = "dialog", includeWindow = true)
        compose.onNodeWithText("Close").performClick()
    }

    @Test
    fun rendersFocusedAndPressedStates() {
        compose.runOnUiThread { compose.activity.enableEdgeToEdge() }
        compose.setContent { NoirInteractionPreview() }
        capture(name = "interaction")
    }

    private fun capture(
        name: String,
        includeWindow: Boolean = false,
    ) {
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val destination = instrumentation.targetContext.filesDir
            .resolve("phase17-components")
            .apply { mkdirs() }
        val bitmap = if (includeWindow) {
            checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        } else {
            compose.onRoot().captureToImage().asAndroidBitmap()
        }
        try {
            destination.resolve("$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally {
            bitmap.recycle()
        }
    }
}
