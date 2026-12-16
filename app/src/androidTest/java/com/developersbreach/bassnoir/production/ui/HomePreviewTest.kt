package com.developersbreach.bassnoir.production.ui

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.developersbreach.bassnoir.feature.home.HomeActive
import com.developersbreach.bassnoir.feature.home.HomeBluetoothSpeaker
import com.developersbreach.bassnoir.feature.home.HomeOff
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomePreviewTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun home_active() {
        compose.setContent { HomeActive() }
        compose
            .onNodeWithText("Awakened")
            .assertIsOn()
        compose
            .onNodeWithText("65%")
            .assertExists()
        compose
            .onNodeWithContentDescription(
                "Expected media output: Bose QuietComfort Ultra Headphones, Bluetooth",
            ).assertExists()
    }

    @Test
    fun home_off() {
        compose.setContent { HomeOff() }
        compose
            .onNodeWithText("Dormant")
            .assertIsOff()
        compose
            .onNodeWithText("Dormant")
            .performClick()
        compose
            .onNodeWithText("Awakened")
            .assertIsOn()
    }

    @Test
    fun home_route_bt_speaker() {
        compose.setContent { HomeBluetoothSpeaker() }
        compose
            .onNodeWithText("Awakened")
            .assertIsOn()
        compose
            .onNodeWithContentDescription("Expected media output: JBL Flip 6, Bluetooth")
            .assertExists()
    }
}
