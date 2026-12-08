package com.developersbreach.bassnoir.feature.notifications.screen

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.developersbreach.bassnoir.core.datastore.PreferenceUpdate
import com.developersbreach.bassnoir.core.designsystem.NoirColors
import com.developersbreach.bassnoir.core.designsystem.NoirNotice
import com.developersbreach.bassnoir.core.designsystem.NoirPrimaryButton
import com.developersbreach.bassnoir.core.designsystem.NoirSettingRow
import com.developersbreach.bassnoir.core.designsystem.NoirSettingSwitch
import com.developersbreach.bassnoir.core.designsystem.NoirSupportScreen
import com.developersbreach.bassnoir.core.designsystem.NoirText
import com.developersbreach.bassnoir.core.designsystem.NoirTextRole
import com.developersbreach.bassnoir.core.ui.resolve
import com.developersbreach.bassnoir.feature.notifications.NotificationsEvent
import com.developersbreach.bassnoir.feature.notifications.NotificationsState
import com.developersbreach.bassnoir.feature.notifications.R

@Composable
fun NotificationsScreen(
    state: NotificationsState,
    back: () -> Unit,
    onEvent: (NotificationsEvent) -> Unit,
) {
    val enabled = !state.loading && !state.saving && state.failure == null
    NoirSupportScreen(
        title = stringResource(R.string.notifications_title),
        backLabel = stringResource(R.string.notifications_back),
        onBack = back,
    ) {
        if (state.loading) {
            NoirNotice(message = stringResource(R.string.notifications_loading), warning = false)
        }
        state.failure?.let {
            NoirNotice(message = it.resolve(), warning = true)
            if (state.canRetry) {
                NoirPrimaryButton(
                    label = stringResource(R.string.notifications_retry),
                    onClick = {
                        onEvent(NotificationsEvent.Retry)
                    },
                )
            }
        }

        NoirNotice(
            message = stringResource(
                if (state.permissionEnabled) R.string.notifications_allowed else R.string.notifications_denied,
            ),
            warning = false,
        )
        state.systemFailure?.let {
            NoirNotice(message = it.resolve(), warning = true)
        }
        NoirSettingRow(
            title = stringResource(R.string.notifications_system),
            description = stringResource(R.string.notifications_system_description),
            onClick = {
                onEvent(NotificationsEvent.OpenSystemSettings)
            },
        )
        NoirText(
            text = stringResource(R.string.notifications_live),
            role = NoirTextRole.Detail,
            color = NoirColors.Violet,
        )
        NoirNotice(message = stringResource(R.string.notifications_gated), warning = false)
        NoirSettingSwitch(
            title = stringResource(R.string.notifications_depth),
            description = stringResource(R.string.notifications_depth_description),
            checked = state.preferences.showDepthInStatus,
            enabled = enabled,
        ) {
            onEvent(NotificationsEvent.Update(value = PreferenceUpdate.ShowDepthInStatus(enabled = it)))
        }
    }
}
