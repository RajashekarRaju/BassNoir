package com.developersbreach.bassnoir.production.ui

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.developersbreach.bassnoir.production.ui.di.onboardingTestGraph
import org.junit.Test
import org.junit.runner.RunWith

/** Native accessibility interactions avoid Android 17's unrelated Espresso initialization failure. */
@RunWith(AndroidJUnit4::class)
class OnboardingRuntimeTest {

    @Test
    fun navigationRecreationCompletionAndDormantStartup() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val preferences = TestAppPreferences(complete = false)
        val graph = onboardingTestGraph(preferences = preferences)

        val driver = NativeOnboardingDriver(directoryName = "onboarding-review/runtime")

        fun await(
            label: String,
        ): AccessibilityNodeInfo {
            return driver.await(label)
        }

        fun click(
            label: String,
        ) {
            driver.click(label)
        }

        fun capture(
            id: String,
        ) {
            driver.capture(id)
        }

        fun continuePermissions() {
            // The navigation test preserves the real app-wide notification choice.
            val root = instrumentation.uiAutomation.rootInActiveWindow
            val label = when {
                driver.find(root, "Not now") != null -> "Not now"
                driver.find(root, "Continue without notifications") != null -> "Continue without notifications"
                else -> "Continue"
            }
            click(label)
        }
        try {
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                fun render() {
                    scenario.onActivity { activity ->
                        activity.enableEdgeToEdge()
                        activity.setContent { BassNoirApp(graph = graph, motion = false) }
                    }
                }
                render()
                await("01 / WELCOME")
                check(driver.find(instrumentation.uiAutomation.rootInActiveWindow, "Back") == null)
                capture("onboard_welcome")
                click("Continue")
                await("02 / COMPATIBILITY")
                capture("onboard_compatibility")
                click("Back")
                await("01 / WELCOME")
                click("Continue")
                await("02 / COMPATIBILITY")
                click("Continue")
                await("03 / PERMISSIONS")
                capture("onboard_permissions")
                instrumentation.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                await("02 / COMPATIBILITY")
                click("Continue")
                await("03 / PERMISSIONS")
                scenario.recreate()
                render()
                await("03 / PERMISSIONS")
                continuePermissions()
                await("READY")
                capture("onboard_ready")
                click("Back")
                await("03 / PERMISSIONS")
                continuePermissions()
                await("READY")
                click("Get started")
                await("Dormant")
                capture("home_off")
                scenario.recreate()
                render()
                await("Dormant")
            }
        } finally {
            graph.close()
        }
    }
}
