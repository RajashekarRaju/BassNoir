package com.developersbreach.bassnoir.production.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.developersbreach.bassnoir.preview.PreviewGalleryCase
import com.developersbreach.bassnoir.preview.PreviewGalleryContent
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Executes every Studio entry, checks actual pixels and retains one image per case. No real audio. */
@RunWith(AndroidJUnit4::class)
class PreviewGalleryRenderTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun everyGalleryEntryRendersAtItsPreviewSize() {
        val current = mutableStateOf(PreviewGalleryCase.entries.first())
        compose.runOnUiThread { compose.activity.enableEdgeToEdge() }
        compose.setContent {
            val height = when (current.value.group) {
                "02 Depth" -> 300
                "03 Signal Path" -> 160
                else -> 844
            }
            Box(Modifier.requiredSize(390.dp, height.dp)) {
                PreviewGalleryContent(case = current.value)
            }
        }
        val directory = InstrumentationRegistry
            .getInstrumentation()
            .targetContext.filesDir
            .resolve("preview-gallery")
            .apply { mkdirs() }
        PreviewGalleryCase.entries.forEach { case ->
            compose.runOnIdle { current.value = case }
            compose.waitForIdle()
            val bitmap = compose
                .onNodeWithTag("preview-gallery")
                .assertIsDisplayed()
                .captureToImage()
            val pixels = bitmap.toPixelMap()
            val colors = buildSet {
                for (row in 0 until 24) {
                    for (column in 0 until 24) {
                        add(pixels[column * (pixels.width - 1) / 23, row * (pixels.height - 1) / 23])
                    }
                }
            }
            assertTrue("${case.name}: preview drew a blank surface", colors.size > 3)
            val group = directory
                .resolve(case.name)
                .apply { mkdirs() }
            group
                .resolve("${case.stateId}.png")
                .outputStream()
                .use {
                    assertTrue(bitmap.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            Log.i("BassNoirPreviewGallery", "rendered=${case.name} state=${case.stateId}")
        }
    }
}
