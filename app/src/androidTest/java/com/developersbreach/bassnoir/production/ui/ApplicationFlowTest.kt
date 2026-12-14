package com.developersbreach.bassnoir.production.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.developersbreach.bassnoir.core.datastore.AppPreferencesRepository
import com.developersbreach.bassnoir.core.datastore.DepthPreferences
import com.developersbreach.bassnoir.core.datastore.DepthPreferencesRepository
import com.developersbreach.bassnoir.core.datastore.PreferenceFailure
import com.developersbreach.bassnoir.core.datastore.PreferenceRead
import com.developersbreach.bassnoir.di.createBassNoirGraph
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.dsl.module

@RunWith(AndroidJUnit4::class)
class ApplicationFlowTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun firstLaunchCompletesOnlyThroughReadyThenAllSupportingDestinationsAreReachable() {
        val preferences = TestAppPreferences(complete = false)
        compose.setContent {
            val context = LocalContext.current.applicationContext
            val graph = remember {
                createBassNoirGraph(
                    context = context,
                    overrides = listOf(
                        module {
                            single<AppPreferencesRepository> { preferences }
                            single<DepthPreferencesRepository> {
                                object : DepthPreferencesRepository {

                                    override val preferences = flowOf<PreferenceRead>(
                                        PreferenceRead.Available(preferences = DepthPreferences()),
                                    )

                                    override suspend fun save(
                                        value: DepthPreferences,
                                    ): PreferenceFailure? {
                                        return null
                                    }
                                }
                            }
                        },
                    ),
                )
            }
            DisposableEffect(graph) { onDispose { graph.close() } }
            BassNoirApp(graph = graph, motion = false)
        }
        compose.waitUntil(10_000) {
            compose
                .onAllNodesWithText("Continue")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        capture(id = "onboard_welcome")
        compose
            .onNodeWithText("Continue")
            .performClick()
        capture(id = "onboard_compatibility")
        compose
            .onNodeWithContentDescription("Back")
            .performClick()
        compose
            .onNodeWithText("Sound, with\nmore depth.")
            .assertExists()
        compose
            .onNodeWithText("Continue")
            .performClick()
        compose
            .onNodeWithText("Continue")
            .performClick()
        capture(id = "onboard_permissions")
        compose
            .onNodeWithText("Continue")
            .performClick()
        capture(id = "onboard_ready")
        compose
            .onNodeWithText("Get started")
            .performClick()
        compose
            .onNodeWithText("Dormant")
            .assertIsOff()
        capture(id = "home_off")
        compose
            .onNodeWithContentDescription("Settings")
            .performClick()
        capture(id = "settings_default")
        compose
            .onNodeWithText("Notifications")
            .performScrollTo()
            .performClick()
        capture(id = "settings_notifications")
        compose
            .onNodeWithContentDescription("Back")
            .performClick()
        compose
            .onNodeWithText("Quick Settings tile")
            .performScrollTo()
            .performClick()
        capture(id = "settings_tile")
        compose
            .onNodeWithContentDescription("Back")
            .performClick()
        compose
            .onNodeWithText("Audio compatibility")
            .performScrollTo()
            .performClick()
        capture(id = "compat_overview")
        compose
            .onNodeWithText("View service status")
            .performScrollTo()
            .performClick()
        capture(id = "status_off")
        compose
            .onNodeWithContentDescription("Back")
            .performClick()
        compose
            .onNodeWithText("Sound, on Android’s terms.")
            .assertExists()
        compose
            .onNodeWithContentDescription("Back")
            .performClick()
        compose
            .onNodeWithText("About Bass Noir")
            .performScrollTo()
            .performClick()
        capture(id = "about")
        compose.onNodeWithText("Open-source licenses").performScrollTo().performClick()
        compose.onNodeWithText("Close").assertExists()
        capture(id = "about_licenses")
        compose.onNodeWithText("Close").performClick()
        compose
            .onNodeWithContentDescription("Back")
            .performClick()
        compose
            .onNodeWithContentDescription("Back")
            .performClick()
        compose
            .onNodeWithText("Dormant")
            .assertIsOff()
    }

    private fun capture(
        id: String,
    ) {
        compose.waitForIdle()
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        Thread.sleep(300)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = context.filesDir
            .resolve("phase1-review")
            .apply { mkdirs() }
        InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot().let { bitmap ->
            directory
                .resolve("$id.png")
                .outputStream()
                .use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
        }
    }
}
