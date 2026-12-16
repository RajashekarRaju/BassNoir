package com.developersbreach.bassnoir.production.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.developersbreach.bassnoir.feature.notifications.NotificationsState
import com.developersbreach.bassnoir.feature.notifications.screen.NotificationsScreen
import com.developersbreach.bassnoir.feature.onboarding.OnboardingState
import com.developersbreach.bassnoir.feature.onboarding.OnboardingStep
import com.developersbreach.bassnoir.feature.onboarding.screen.OnboardingScreen
import com.developersbreach.bassnoir.feature.quicksettings.QuickSettingsState
import com.developersbreach.bassnoir.feature.quicksettings.screen.QuickSettingsScreen
import com.developersbreach.bassnoir.feature.settings.SettingsState
import com.developersbreach.bassnoir.feature.settings.screen.SettingsScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Reachability checks; these do not substitute for a spoken TalkBack or visual review. */
@RunWith(AndroidJUnit4::class)
class SupportResponsiveTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun largeTextCompactRtlKeepsForwardAndBackControlsReachable() {
        checkScreens(largeText = true)
    }

    @Test
    fun landscapeKeepsForwardAndBackControlsReachable() {
        checkScreens(largeText = false)
    }

    private fun checkScreens(
        largeText: Boolean,
    ) {
        val screen = mutableIntStateOf(0)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, if (largeText) 2f else 1f),
                LocalLayoutDirection provides if (largeText) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                Box(Modifier.requiredSize(if (largeText) 320.dp else 390.dp, 360.dp)) {
                    when (screen.intValue) {
                        0 -> OnboardingScreen(
                            state = OnboardingState(step = OnboardingStep.Welcome),
                            back = {},
                            next = {},
                        )

                        1 -> SettingsScreen(state = SettingsState(loading = false), back = {}, onEvent = {})

                        2 -> NotificationsScreen(state = NotificationsState(loading = false), back = {}, onEvent = {})

                        else -> QuickSettingsScreen(state = QuickSettingsState(), back = {}, onEvent = {})
                    }
                }
            }
        }
        compose
            .onNodeWithText("Continue")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        compose.runOnIdle { screen.intValue = 1 }
        compose
            .onNodeWithText("About Bass Noir")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        compose
            .onNodeWithContentDescription("Back")
            .assertIsDisplayed()
        compose.runOnIdle { screen.intValue = 2 }
        compose
            .onNodeWithContentDescription("Show Depth in status")
            .performScrollTo()
            .assertIsDisplayed()
        compose
            .onNodeWithContentDescription("Back")
            .assertIsDisplayed()
        compose.runOnIdle { screen.intValue = 3 }
        compose
            .onNodeWithText("Add tile")
            .performScrollTo()
            .assertIsDisplayed()
        compose
            .onNodeWithContentDescription("Back")
            .assertIsDisplayed()
    }
}
