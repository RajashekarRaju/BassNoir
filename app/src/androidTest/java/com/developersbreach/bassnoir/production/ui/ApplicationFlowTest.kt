package com.developersbreach.bassnoir.production.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.developersbreach.bassnoir.core.datastore.*
import com.developersbreach.bassnoir.di.createBassNoirGraph
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.dsl.module

@RunWith(AndroidJUnit4::class)
class ApplicationFlowTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun firstLaunchCompletesOnlyThroughReadyThenAllSupportingDestinationsAreReachable() {
        val preferences = TestAppPreferences(complete = false)
        compose.setContent {
            val context = LocalContext.current.applicationContext
            val graph = remember { createBassNoirGraph(context, listOf(module {
                single<AppPreferencesRepository> { preferences }
                single<DepthPreferencesRepository> { object : DepthPreferencesRepository {
                    override val preferences = flowOf<PreferenceRead>(PreferenceRead.Available(DepthPreferences()))
                    override suspend fun save(value: DepthPreferences): PreferenceFailure? = null
                } }
            })) }
            DisposableEffect(graph) { onDispose { graph.close() } }
            BassNoirApp(graph, motion = false)
        }
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Continue").fetchSemanticsNodes().isNotEmpty() }
        capture("onboard_welcome")
        compose.onNodeWithText("Continue").performClick()
        capture("onboard_compatibility")
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Sound, with\nmore depth.").assertExists()
        compose.onNodeWithText("Continue").performClick()
        compose.onNodeWithText("Continue").performClick()
        capture("onboard_permissions")
        compose.onNodeWithText("Continue").performClick()
        capture("onboard_ready")
        compose.onNodeWithText("Get started").performClick()
        compose.onNodeWithText("Dormant").assertIsOff()
        capture("home_off")
        compose.onNodeWithContentDescription("Open menu").performClick()
        capture("home_menu")
        compose.onNodeWithText("Settings").performClick()
        capture("settings_default")
        compose.onNodeWithText("Notifications").performScrollTo().performClick()
        capture("settings_notifications")
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Quick Settings tile").performScrollTo().performClick()
        capture("settings_tile")
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Audio compatibility").performScrollTo().performClick()
        capture("compat_overview")
        compose.onNodeWithText("View service status").performScrollTo().performClick()
        capture("status_off")
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Sound, on Android’s terms.").assertExists()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("About Bass Noir").performScrollTo().performClick()
        capture("about")
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Dormant").assertIsOff()
    }

    private fun capture(id: String) {
        compose.waitForIdle()
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        Thread.sleep(300)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = context.filesDir.resolve("phase1-review").apply { mkdirs() }
        InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot().let { bitmap ->
            directory.resolve("$id.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
