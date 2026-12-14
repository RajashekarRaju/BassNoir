package com.developersbreach.bassnoir.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.developersbreach.bassnoir.core.datastore.AppPreferences
import com.developersbreach.bassnoir.core.datastore.PreferenceFailure
import com.developersbreach.bassnoir.feature.settings.screen.SettingsScreen

@Preview(name = "settings_default", widthDp = 390, heightDp = 844)
@Composable
fun SettingsDefaultPreview() {
    SettingsScreen(state = SettingsState(loading = false), back = {}, onEvent = {})
}

@Preview(name = "settings_preferences_off", widthDp = 390, heightDp = 844)
@Composable
fun SettingsPreferencesOffPreview() {
    SettingsScreen(
        state = SettingsState(
            preferences = AppPreferences(rememberDepth = false, rememberRequest = false),
            loading = false,
        ),
        back = {},
        onEvent = {},
    )
}

@Preview(name = "settings_limited", widthDp = 390, heightDp = 844)
@Composable
fun SettingsLimitedPreview() {
    SettingsScreen(
        state = SettingsState(loading = false, readFailure = PreferenceFailure.Read),
        back = {},
        onEvent = {},
    )
}
