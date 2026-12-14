package com.developersbreach.bassnoir.feature.notifications.screen

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.developersbreach.bassnoir.core.datastore.PreferenceUpdate
import com.developersbreach.bassnoir.core.designsystem.NoirIcons
import com.developersbreach.bassnoir.core.designsystem.NoirLoadingIndicator
import com.developersbreach.bassnoir.core.designsystem.NoirNotice
import com.developersbreach.bassnoir.core.designsystem.NoirSecondaryButton
import com.developersbreach.bassnoir.core.designsystem.NoirSectionHeading
import com.developersbreach.bassnoir.core.designsystem.NoirSettingRow
import com.developersbreach.bassnoir.core.designsystem.NoirSettingSwitch
import com.developersbreach.bassnoir.core.designsystem.NoirSpacing
import com.developersbreach.bassnoir.core.designsystem.NoirSupportScreen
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
    val enabled = state.canEdit
    NoirSupportScreen(
        title = stringResource(R.string.notifications_title),
        backLabel = stringResource(R.string.notifications_back),
        onBack = back,
        contentSpacing = NoirSpacing.ControlPadding,
    ) {
        if (state.loading) {
            NoirLoadingIndicator()
            NoirNotice(message = stringResource(R.string.notifications_loading), warning = false)
        }
        state.failure?.let {
            NoirNotice(message = it.resolve(), warning = true)
            if (state.canRetry) {
                NoirSecondaryButton(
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
            icon = NoirIcons.Bell,
        )
        NoirSectionHeading(title = stringResource(R.string.notifications_live))
        NoirNotice(message = stringResource(R.string.notifications_gated), warning = false)
        NoirSettingSwitch(
            title = stringResource(R.string.notifications_depth),
            description = stringResource(R.string.notifications_depth_description),
            checked = state.preferences.showDepthInStatus,
            icon = NoirIcons.Wave,
            enabled = enabled,
        ) {
            onEvent(NotificationsEvent.Update(value = PreferenceUpdate.ShowDepthInStatus(enabled = it)))
        }
    }
}
