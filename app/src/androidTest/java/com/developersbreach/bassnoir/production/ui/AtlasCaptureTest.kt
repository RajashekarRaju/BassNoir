package com.developersbreach.bassnoir.production.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.developersbreach.bassnoir.feature.home.AtlasHome
import com.developersbreach.bassnoir.feature.servicestatus.AtlasStatus
import com.developersbreach.bassnoir.production.backend.AtlasFixtures
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Static design fixtures: captures do not establish runtime enhancement or device compatibility. */
@RunWith(AndroidJUnit4::class)
class AtlasCaptureTest {

    @Test
    fun captureApprovedComponentAndStatusStates() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        assumeTrue(InstrumentationRegistry.getArguments().getString("captureAtlas") == "true")
        val directory = instrumentation.targetContext.filesDir
            .resolve("atlas-review")
            .apply { mkdirs() }
        val ids = AtlasFixtures.home.keys + AtlasFixtures.depth.keys + AtlasFixtures.routeStates.keys +
            AtlasFixtures.modes.keys.map { "status_$it" }
        val current = mutableStateOf(ids.first())
        ActivityScenario
            .launch(ComponentActivity::class.java)
            .use { scenario ->
                scenario.onActivity { activity ->
                    activity.enableEdgeToEdge()
                    activity.setContent {
                        if (current.value.startsWith("status_")) {
                            AtlasStatus(stateId = current.value)
                        } else {
                            AtlasHome(stateId = current.value)
                        }
                    }
                }
                ids.forEach { id ->
                    instrumentation.runOnMainSync { current.value = id }
                    instrumentation.waitForIdleSync()
                    Thread.sleep(400)
                    val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
                    try {
                        directory
                            .resolve("$id.png")
                            .outputStream()
                            .use {
                                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                            }
                    } finally {
                        bitmap.recycle()
                    }
                }
            }
    }
}
