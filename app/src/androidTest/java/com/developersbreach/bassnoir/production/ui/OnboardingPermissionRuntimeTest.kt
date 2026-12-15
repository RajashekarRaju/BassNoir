package com.developersbreach.bassnoir.production.ui

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.app.Application
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.developersbreach.bassnoir.core.datastore.AppPreferenceRead
import com.developersbreach.bassnoir.feature.onboarding.R as OnboardingResources
import com.developersbreach.bassnoir.production.ui.di.onboardingTestGraph
import org.junit.Test
import org.junit.runner.RunWith

/** Exercises actual system permission UI; no preview permission states or fake grants. */
@RunWith(AndroidJUnit4::class)
class OnboardingPermissionRuntimeTest {

    private val reviewDirectory = "onboarding-review/permission-runtime/" +
        (InstrumentationRegistry.getArguments().getString("permissionReviewId") ?: "manual")

    @Test
    fun nativeDialogDismissalDenialRetrySettingsAndRecreation() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val permission = Manifest.permission.POST_NOTIFICATIONS
        check(context.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
            "Prepare permission state with scripts/verify-onboarding-permissions.py before running this test"
        }
        val driver = NativeOnboardingDriver(directoryName = reviewDirectory)
        val preferences = TestAppPreferences(complete = false)
        val graph = onboardingTestGraph(preferences = preferences)

        fun back() {
            instrumentation.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            Thread.sleep(300)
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
                driver.await("01 / WELCOME")
                driver.capture("welcome")
                driver.click("Continue")
                driver.await("02 / COMPATIBILITY")
                driver.click("Continue")
                driver.await("03 / PERMISSIONS")
                driver.await("Allow notifications")
                driver.capture("not_requested")
                driver.click("Allow notifications")
                driver.await("Allow")
                driver.capture("native_dialog")
                // System Back dismisses the native prompt without recording denial.
                back()
                driver.await("No new permission choice was confirmed. You can continue without notifications.")
                driver.capture("dismissed")
                check(
                    !(preferences.snapshots.value as AppPreferenceRead.Available)
                        .value.notificationDenialObserved,
                )
                scenario.recreate()
                render()
                driver.await("03 / PERMISSIONS")
                driver.click("Allow notifications")
                driver.await("Allow")
                driver.click("Don't allow")
                driver.await("Notification access was declined. You can continue without notifications.")
                driver.capture("denied")
                driver.click("Allow notifications")
                driver.await("Allow")
                driver.click("Don't allow")
                driver.await("Open notification settings")
                driver.capture("settings_required")
                driver.click("Open notification settings")
                driver.await("All BassNoir notifications")
                driver.capture("android_settings")
                driver.click("All BassNoir notifications")
                back()
                driver.await(
                    context.getString(OnboardingResources.string.onboarding_notifications_enabled),
                )
                driver.capture("granted")
                scenario.recreate()
                render()
                driver.await("03 / PERMISSIONS")
                driver.click("Continue")
                driver.await("READY")
                driver.click("Get started")
                driver.await("Dormant")
                driver.capture("completed_dormant")
                check(context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED)
            }
        } finally {
            graph.close()
        }
    }

    @Test
    fun nativeGrantSurvivesActivityRecreation() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        check(context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
        val preferences = TestAppPreferences(complete = false)
        val graph = onboardingTestGraph(preferences = preferences)
        val driver = NativeOnboardingDriver(directoryName = reviewDirectory)
        lateinit var currentActivity: ComponentActivity
        val application = context.applicationContext as Application
        val callbacks = object : Application.ActivityLifecycleCallbacks {

            override fun onActivityPostCreated(
                activity: Activity,
                savedInstanceState: Bundle?,
            ) {
                if (activity.javaClass != ComponentActivity::class.java) return
                currentActivity = activity as ComponentActivity
                currentActivity.enableEdgeToEdge()
                currentActivity.setContent { BassNoirApp(graph = graph, motion = false) }
            }

            override fun onActivityCreated(
                activity: Activity,
                savedInstanceState: Bundle?,
            ) {
            }

            override fun onActivityStarted(
                activity: Activity,
            ) {
            }

            override fun onActivityResumed(
                activity: Activity,
            ) {
            }

            override fun onActivityPaused(
                activity: Activity,
            ) {
            }

            override fun onActivityStopped(
                activity: Activity,
            ) {
            }

            override fun onActivitySaveInstanceState(
                activity: Activity,
                outState: Bundle,
            ) {
            }

            override fun onActivityDestroyed(
                activity: Activity,
            ) {
            }
        }
        application.registerActivityLifecycleCallbacks(callbacks)
        try {
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                driver.await("01 / WELCOME")
                driver.click("Continue")
                driver.await("02 / COMPATIBILITY")
                driver.click("Continue")
                driver.await("03 / PERMISSIONS")
                driver.click("Allow notifications")
                driver.await("Allow")
                driver.capture("grant_native_dialog")
                // Recreate directly: ActivityScenario's focus trampoline interrupts native dialogs.
                instrumentation.runOnMainSync { currentActivity.recreate() }
                driver.await("Allow")
                driver.click("Allow")
                driver.await(
                    context.getString(OnboardingResources.string.onboarding_notifications_enabled),
                )
                driver.capture("native_granted")
                scenario.recreate()
                driver.await("03 / PERMISSIONS")
                driver.click("Continue")
                driver.await("READY")
                check(!(preferences.snapshots.value as AppPreferenceRead.Available).value.onboardingComplete)
                check(
                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                        PackageManager.PERMISSION_GRANTED,
                )
            }
        } finally {
            application.unregisterActivityLifecycleCallbacks(callbacks)
            graph.close()
        }
    }
}
