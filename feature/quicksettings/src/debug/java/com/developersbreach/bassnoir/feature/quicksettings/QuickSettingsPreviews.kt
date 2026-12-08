package com.developersbreach.bassnoir.feature.quicksettings

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.developersbreach.bassnoir.feature.quicksettings.screen.QuickSettingsScreen

@Preview(name = "settings_tile", widthDp = 390, heightDp = 844)
@Composable
fun QuickSettingsSetupPreview() {
    QuickSettingsScreen(state = QuickSettingsState(), back = {}, onEvent = {})
}
