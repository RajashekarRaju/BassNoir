package com.developersbreach.bassnoir.feasibility.ui

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.developersbreach.bassnoir.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FeasibilityLauncherTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun debugLauncherOpensTheProbeAndAutomationControls() {
        compose.onNodeWithText("Bass Noir audio probe").assertExists()
        compose.onNodeWithText("Run all diagnostics").assertExists()
        compose.onNodeWithText("Play test tone").assertExists()
    }
}
