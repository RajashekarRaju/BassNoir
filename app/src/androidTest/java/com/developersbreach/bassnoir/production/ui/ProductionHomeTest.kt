package com.developersbreach.bassnoir.production.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.developersbreach.bassnoir.BassNoirApplication
import com.developersbreach.bassnoir.MainActivity
import com.developersbreach.bassnoir.production.backend.UnavailablePlaybackBackend
import com.developersbreach.bassnoir.production.domain.PlaybackBackend
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProductionHomeTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun launcherUsesRealUnavailableBackendAndKeepsRequestAcrossNavigation() {
        val application = InstrumentationRegistry
            .getInstrumentation()
            .targetContext.applicationContext as BassNoirApplication
        assumeTrue(
            "Unavailable-build UI contract only; supported runtime has a separate native permission/session suite.",
            application.dependencies.get<PlaybackBackend>() is UnavailablePlaybackBackend,
        )
        // Fresh installs complete real onboarding before exercising Home.
        compose.waitForIdle()
        if (compose
                .onAllNodes(hasText("Continue"))
                .fetchSemanticsNodes()
                .isNotEmpty()
        ) {
            repeat(3) {
                compose
                    .onNodeWithText("Continue")
                    .performClick()
            }
            compose
                .onNodeWithText("Get started")
                .performClick()
            compose.waitForIdle()
        }
        compose
            .onNodeWithText("Dormant")
            .assertIsOff()
        compose
            .onNodeWithContentDescription("Depth")
            .performSemanticsAction(SemanticsActions.SetProgress) {
                it(25f)
            }
        compose
            .onNodeWithText("25%")
            .assertExists()
        compose
            .onNode(
                hasContentDescription("Expected media output:", substring = true),
            ).assertExists()

        compose
            .onNodeWithText("Dormant")
            .performClick()
        compose
            .onNodeWithText("Unavailable")
            .assertIsOn()
        compose
            .onNodeWithText("Awakened")
            .assertDoesNotExist()
        compose
            .onNodeWithContentDescription("Settings")
            .performClick()
        compose
            .onNodeWithText("Service status")
            .performScrollTo()
            .performClick()

        compose.activityRule.scenario.recreate()
        compose
            .onNodeWithText("Bass enhancement is unavailable in this build.")
            .assertExists()
        compose
            .onNodeWithText("25%")
            .assertExists()
        compose
            .onNodeWithText("Disable request")
            .performClick()
        compose
            .onNodeWithContentDescription("Back")
            .performClick()
        compose
            .onNodeWithContentDescription("Back")
            .performClick()
        compose
            .onNodeWithText("Dormant")
            .assertIsOff()
        compose
            .onNodeWithText("25%")
            .assertExists()
        compose
            .onNodeWithContentDescription("Depth")
            .performSemanticsAction(SemanticsActions.SetProgress) {
                it(65f)
            }
    }
}
