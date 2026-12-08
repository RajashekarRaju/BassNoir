package com.developersbreach.bassnoir.feature.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.developersbreach.bassnoir.core.datastore.PreferenceUpdate
import com.developersbreach.bassnoir.core.designsystem.NoirColors
import com.developersbreach.bassnoir.core.designsystem.NoirIcons
import com.developersbreach.bassnoir.core.designsystem.NoirNotice
import com.developersbreach.bassnoir.core.designsystem.NoirPrimaryButton
import com.developersbreach.bassnoir.core.designsystem.NoirSettingRow
import com.developersbreach.bassnoir.core.designsystem.NoirSettingSwitch
import com.developersbreach.bassnoir.core.designsystem.NoirSupportScreen
import com.developersbreach.bassnoir.core.designsystem.NoirText
import com.developersbreach.bassnoir.core.designsystem.NoirTextRole
import com.developersbreach.bassnoir.core.navigation.NoirRoute
import com.developersbreach.bassnoir.core.ui.resolve
import com.developersbreach.bassnoir.feature.settings.R
import com.developersbreach.bassnoir.feature.settings.SettingsEvent
import com.developersbreach.bassnoir.feature.settings.SettingsState

@Composable
fun SettingsScreen(
    state: SettingsState,
    back: () -> Unit,
    onEvent: (SettingsEvent) -> Unit,
) {
    val enabled = !state.loading && !state.saving && state.failure == null
    NoirSupportScreen(
        title = stringResource(R.string.settings_title),
        backLabel = stringResource(R.string.settings_back),
        onBack = back,
    ) {
        if (state.loading) {
            NoirNotice(message = stringResource(R.string.settings_loading), warning = false)
        }
        state.failure?.let {
            NoirNotice(message = it.resolve(), warning = true)
            if (state.canRetry) {
                NoirPrimaryButton(
                    label = stringResource(R.string.settings_retry),
                    onClick = {
                        onEvent(SettingsEvent.Retry)
                    },
                )
            }
        }

        NoirText(
            text = stringResource(R.string.settings_listening),
            role = NoirTextRole.Detail,
            color = NoirColors.Violet,
        )
        NoirSettingSwitch(
            title = stringResource(R.string.settings_depth),
            description = stringResource(R.string.settings_depth_description),
            checked = state.preferences.rememberDepth,
            enabled = enabled,
            icon = NoirIcons.Wave,
        ) {
            onEvent(SettingsEvent.Update(value = PreferenceUpdate.RememberDepth(enabled = it)))
        }
        NoirSettingSwitch(
            title = stringResource(R.string.settings_request),
            description = stringResource(
                R.string.settings_request_saved,
                stringResource(
                    if (state.preferences.rememberedRequest) {
                        R.string.settings_request_on
                    } else {
                        R.string.settings_request_off
                    },
                ),
            ),
            checked = state.preferences.rememberRequest,
            enabled = enabled,
            icon = NoirIcons.Power,
        ) {
            onEvent(SettingsEvent.Update(value = PreferenceUpdate.RememberRequest(enabled = it)))
        }
        NoirSettingSwitch(
            title = stringResource(R.string.settings_automation),
            description = stringResource(R.string.settings_automation_description),
            checked = false,
            enabled = false,
            icon = NoirIcons.Alert,
        ) {}
        NoirText(text = stringResource(R.string.settings_system), role = NoirTextRole.Detail, color = NoirColors.Violet)
        NoirSettingRow(
            title = stringResource(R.string.settings_notifications),
            description = stringResource(R.string.settings_notifications_description),
            onClick = {
                onEvent(SettingsEvent.Navigate(destination = NoirRoute.Notifications))
            },
            icon = NoirIcons.Bell,
        )
        NoirSettingRow(
            title = stringResource(R.string.settings_tile),
            description = stringResource(R.string.settings_tile_description),
            onClick = {
                onEvent(SettingsEvent.Navigate(destination = NoirRoute.QuickSettings))
            },
            icon = NoirIcons.Tile,
        )
        NoirText(
            text = stringResource(R.string.settings_support),
            role = NoirTextRole.Detail,
            color = NoirColors.Violet,
        )
        NoirSettingRow(
            title = stringResource(R.string.settings_compatibility),
            description = stringResource(R.string.settings_compatibility_description),
            onClick = {
                onEvent(SettingsEvent.Navigate(destination = NoirRoute.Compatibility))
            },
            icon = NoirIcons.Shield,
        )
        NoirSettingRow(
            title = stringResource(R.string.settings_status),
            description = stringResource(R.string.settings_status_description),
            onClick = {
                onEvent(SettingsEvent.Navigate(destination = NoirRoute.ServiceStatus))
            },
            icon = NoirIcons.Wave,
        )
        NoirSettingRow(
            title = stringResource(R.string.settings_about),
            description = stringResource(R.string.settings_about_description),
            onClick = {
                onEvent(SettingsEvent.Navigate(destination = NoirRoute.About))
            },
            icon = NoirIcons.Alert,
        )
    }
}
