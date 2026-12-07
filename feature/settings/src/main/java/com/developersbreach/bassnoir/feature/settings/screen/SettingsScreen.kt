package com.developersbreach.bassnoir.feature.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.developersbreach.bassnoir.core.designsystem.*
import com.developersbreach.bassnoir.core.datastore.PreferenceUpdate
import com.developersbreach.bassnoir.core.navigation.NoirRoute
import com.developersbreach.bassnoir.core.ui.resolve
import com.developersbreach.bassnoir.feature.settings.SettingsState
import com.developersbreach.bassnoir.feature.settings.SettingsEvent
import com.developersbreach.bassnoir.feature.settings.R

@Composable
fun SettingsScreen(state: SettingsState, back: () -> Unit, onEvent: (SettingsEvent) -> Unit) {
    val enabled = !state.loading && !state.saving && state.failure == null
    NoirSupportScreen(stringResource(R.string.settings_title), stringResource(R.string.settings_back), back) {
        if (state.loading) NoirNotice(stringResource(R.string.settings_loading), warning = false)
        state.failure?.let { NoirNotice(it.resolve(), warning = true)
            if (state.canRetry) NoirPrimaryButton(stringResource(R.string.settings_retry), { onEvent(SettingsEvent.Retry) }) }

        NoirText(stringResource(R.string.settings_listening), NoirTextRole.Detail, color = NoirColors.Violet)
        NoirSettingSwitch(stringResource(R.string.settings_depth), stringResource(R.string.settings_depth_description), state.preferences.rememberDepth, enabled, icon = NoirIcons.Wave) { onEvent(SettingsEvent.Update(PreferenceUpdate.RememberDepth(it))) }
        NoirSettingSwitch(stringResource(R.string.settings_request), stringResource(R.string.settings_request_saved, stringResource(if (state.preferences.rememberedRequest) R.string.settings_request_on else R.string.settings_request_off)), state.preferences.rememberRequest, enabled, icon = NoirIcons.Power) { onEvent(SettingsEvent.Update(PreferenceUpdate.RememberRequest(it))) }
        NoirSettingSwitch(stringResource(R.string.settings_automation), stringResource(R.string.settings_automation_description), false, false, icon = NoirIcons.Alert) {}
        NoirText(stringResource(R.string.settings_system), NoirTextRole.Detail, color = NoirColors.Violet)
        NoirSettingRow(stringResource(R.string.settings_notifications), stringResource(R.string.settings_notifications_description), { onEvent(SettingsEvent.Navigate(NoirRoute.Notifications)) }, icon = NoirIcons.Bell)
        NoirSettingRow(stringResource(R.string.settings_tile), stringResource(R.string.settings_tile_description), { onEvent(SettingsEvent.Navigate(NoirRoute.QuickSettings)) }, icon = NoirIcons.Tile)
        NoirText(stringResource(R.string.settings_support), NoirTextRole.Detail, color = NoirColors.Violet)
        NoirSettingRow(stringResource(R.string.settings_compatibility), stringResource(R.string.settings_compatibility_description), { onEvent(SettingsEvent.Navigate(NoirRoute.Compatibility)) }, icon = NoirIcons.Shield)
        NoirSettingRow(stringResource(R.string.settings_status), stringResource(R.string.settings_status_description), { onEvent(SettingsEvent.Navigate(NoirRoute.ServiceStatus)) }, icon = NoirIcons.Wave)
        NoirSettingRow(stringResource(R.string.settings_about), stringResource(R.string.settings_about_description), { onEvent(SettingsEvent.Navigate(NoirRoute.About)) }, icon = NoirIcons.Alert)

    }
}
