package com.developersbreach.bassnoir.production.ui

import android.graphics.Bitmap
import android.graphics.Color
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.developersbreach.bassnoir.feature.home.HomeActive
import com.developersbreach.bassnoir.feature.home.HomeBluetoothSpeaker
import com.developersbreach.bassnoir.feature.home.HomeOff
import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Opt-in captures use the emulator's real system bars and the named static debug previews. */
@RunWith(AndroidJUnit4::class)
class HomeReviewCaptureTest {

    @Test
    fun home_active() {
        capture(stateId = "home_active") { HomeActive() }
    }

    @Test
    fun home_off() {
        capture(stateId = "home_off") { HomeOff() }
    }

    @Test
    fun home_route_bt_speaker() {
        capture(stateId = "home_route_bt_speaker") { HomeBluetoothSpeaker() }
    }

    private fun capture(
        stateId: String,
        content: @Composable () -> Unit,
    ) {
        assumeTrue(InstrumentationRegistry.getArguments().getString("captureHome") == "true")
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val directory = File(instrumentation.targetContext.filesDir, "home-review").apply { mkdirs() }
        ActivityScenario
            .launch(ComponentActivity::class.java)
            .use { scenario ->
                scenario.onActivity { activity ->
                    activity.enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                    )
                    activity.setContent(content = content)
                }
                instrumentation.waitForIdleSync()
                SystemClock.sleep(500)
                val image = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
                try {
                    File(directory, "$stateId.png").outputStream().use {
                        check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
                    }
                } finally {
                    image.recycle()
                }
            }
    }
}
