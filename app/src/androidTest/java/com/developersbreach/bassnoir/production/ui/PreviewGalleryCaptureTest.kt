package com.developersbreach.bassnoir.production.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.developersbreach.bassnoir.preview.PreviewGalleryCase
import com.developersbreach.bassnoir.preview.PreviewGalleryContent
import org.junit.Test
import org.junit.runner.RunWith

/** Platform screenshots avoid Espresso's Android 17 input-manager incompatibility. Static fixtures only. */
@RunWith(AndroidJUnit4::class)
class PreviewGalleryCaptureTest {

    @Test
    fun captureEveryScreen() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val directory = instrumentation.targetContext.filesDir
            .resolve("screen-exports")
            .apply { mkdirs() }
        val current = mutableStateOf(PreviewGalleryCase.entries.first())
        ActivityScenario
            .launch(ComponentActivity::class.java)
            .use { scenario ->
                scenario.onActivity { activity ->
                    activity.enableEdgeToEdge()
                    activity.setContent {
                        PreviewGalleryContent(case = current.value)
                    }
                }
                PreviewGalleryCase.entries.forEachIndexed { index, case ->
                    instrumentation.runOnMainSync { current.value = case }
                    instrumentation.waitForIdleSync()
                    Thread.sleep(500)
                    val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
                    try {
                        directory
                            .resolve("%02d_%s_%s.png".format(index + 1, case.name, case.stateId))
                            .outputStream()
                            .use {
                                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                            }
                    } finally {
                        bitmap.recycle()
                    }
                }
            }
    }
}
