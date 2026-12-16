package com.developersbreach.bassnoir.production.ui

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.pm.PackageManager
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.developersbreach.bassnoir.BassNoirApplication
import com.developersbreach.bassnoir.MainActivity
import com.developersbreach.bassnoir.production.domain.PlaybackIntent
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.PlaybackStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Opt-in test of the real Home/backend graph. Never grants audio authority through shell identity. */
@RunWith(AndroidJUnit4::class)
class AudioMonitoringPermissionRuntimeTest {

    @Test
    fun dismissedDeniedAndGrantedNativeAccessRemainIndependentOfActivation() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("audioPermissionReview") == "true")
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        check(context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            "Prepare a clean RECORD_AUDIO permission state before this opt-in test; retain app data."
        }
        val store = (context.applicationContext as BassNoirApplication).dependencies.get<PlaybackStore>()
        val driver = NativeOnboardingDriver(directoryName = "audio-runtime-review/permissions")
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                driver.await("Dormant")
                driver.capture("before")
                driver.click("Dormant")
                driver.await("While using the app")
                driver.capture("native_dialog")
                instrumentation.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                driver.await("Dormant")
                assertEquals(PlaybackRequest.Dormant, store.state.value.request)
                assertFalse(
                    context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
                )
                driver.capture("dismissed")
                scenario.recreate()
                driver.await("Dormant")
                driver.click("Dormant")
                driver.click("Don't allow")
                driver.await("Dormant")
                assertEquals(PlaybackRequest.Dormant, store.state.value.request)
                driver.capture("denied")
                driver.click("Dormant")
                driver.click("While using the app")
                assertTrue(
                    context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
                )
                driver.capture("granted")
                instrumentation.runOnMainSync {
                    store.dispatch(PlaybackIntent.SetRequest(request = PlaybackRequest.Dormant))
                }
                driver.await("Dormant")
                scenario.recreate()
                driver.await("Dormant")
                assertEquals(PlaybackRequest.Dormant, store.state.value.request)
                driver.capture("recreated_dormant")
            }
        } finally {
            instrumentation.runOnMainSync {
                store.dispatch(
                    PlaybackIntent.SetRequest(request = PlaybackRequest.Dormant),
                )
            }
        }
    }
}
