package com.developersbreach.bassnoir.production.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.developersbreach.bassnoir.feature.onboarding.OnboardingNotificationAccess
import com.developersbreach.bassnoir.feature.onboarding.OnboardingState
import com.developersbreach.bassnoir.feature.onboarding.OnboardingStep
import com.developersbreach.bassnoir.feature.onboarding.screen.OnboardingScreen
import com.developersbreach.bassnoir.preview.PreviewGalleryCase
import com.developersbreach.bassnoir.preview.PreviewGalleryContent
import org.junit.Test
import org.junit.runner.RunWith

/** Real device renders of static fixtures; does not grant permissions or attach audio. */
@RunWith(AndroidJUnit4::class)
class OnboardingReviewCaptureTest {

    @Test
    fun captureOnboardingAndSharedRibbonConsumers() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val phase = InstrumentationRegistry.getArguments().getString("reviewPhase") ?: "after"
        val cases = PreviewGalleryCase.entries.filter {
            (it.group == "05 Onboarding") || (
                !it.group.startsWith("90") && it.stateId in setOf(
                    "home_active",
                    "home_off",
                    "home_route_bt_speaker",
                    "about",
                    "audio_compatibility",
                    "quick_settings",
                    "service_status",
                )
            )
        }
        val current = mutableStateOf(cases.first())
        val directory = instrumentation.targetContext.filesDir
            .resolve("onboarding-review/$phase")
            .apply { mkdirs() }
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.enableEdgeToEdge()
                activity.setContent { PreviewGalleryContent(case = current.value) }
            }
            cases.forEach { case ->
                instrumentation.runOnMainSync { current.value = case }
                instrumentation.waitForIdleSync()
                Thread.sleep(500)
                val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
                directory.resolve("${case.stateId}.png").outputStream().use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
                bitmap.recycle()
            }
            OnboardingNotificationAccess.entries.forEach { access ->
                scenario.onActivity { activity ->
                    activity.setContent {
                        OnboardingScreen(
                            state = OnboardingState(step = OnboardingStep.Permissions, notificationAccess = access),
                            back = {},
                            next = {},
                        )
                    }
                }
                instrumentation.waitForIdleSync()
                Thread.sleep(300)
                val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
                directory.resolve("permissions_${access.name}.png").outputStream().use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
                bitmap.recycle()
            }
            listOf("compact_large_text", "rtl").forEach { fixture ->
                val rtl = fixture == "rtl"
                val width = if (rtl) 390.dp else 320.dp
                val height = if (rtl) 844.dp else 480.dp
                scenario.onActivity { activity ->
                    activity.setContent {
                        CompositionLocalProvider(
                            LocalDensity provides
                                Density(LocalDensity.current.density, if (rtl) 1f else 2f),
                            LocalLayoutDirection provides
                                if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                        ) {
                            Box(Modifier.requiredSize(width, height)) {
                                OnboardingScreen(
                                    state = OnboardingState(
                                        step = OnboardingStep.Permissions,
                                        notificationAccess = OnboardingNotificationAccess.SettingsRequired,
                                    ),
                                    back = {},
                                    next = {},
                                )
                            }
                        }
                    }
                }
                instrumentation.waitForIdleSync()
                Thread.sleep(300)
                val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
                directory.resolve("$fixture.png").outputStream().use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
                bitmap.recycle()
            }
        }
    }
}
