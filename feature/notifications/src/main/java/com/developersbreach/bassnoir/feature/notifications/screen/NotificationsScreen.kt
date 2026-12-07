package com.developersbreach.bassnoir.feature.notifications.screen

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.developersbreach.bassnoir.core.designsystem.*
import com.developersbreach.bassnoir.core.datastore.PreferenceUpdate
import com.developersbreach.bassnoir.core.navigation.NoirRoute
import com.developersbreach.bassnoir.core.ui.resolve
import com.developersbreach.bassnoir.feature.notifications.NotificationsState
import com.developersbreach.bassnoir.feature.notifications.NotificationsEvent
import com.developersbreach.bassnoir.feature.notifications.R

@Composable
fun NotificationsScreen(state: NotificationsState, back: () -> Unit, onEvent: (NotificationsEvent) -> Unit) {
    val enabled = !state.loading && !state.saving && state.failure == null
    NoirSupportScreen(stringResource(R.string.notifications_title), stringResource(R.string.notifications_back), back) {
        if (state.loading) NoirNotice(stringResource(R.string.notifications_loading), warning = false)
        state.failure?.let { NoirNotice(it.resolve(), warning = true)
            if (state.canRetry) NoirPrimaryButton(stringResource(R.string.notifications_retry), { onEvent(NotificationsEvent.Retry) }) }

        NoirNotice(stringResource(if (state.permissionEnabled) R.string.notifications_allowed else R.string.notifications_denied), warning = false)
        state.systemFailure?.let { NoirNotice(it.resolve(), warning = true) }
        NoirSettingRow(stringResource(R.string.notifications_system), stringResource(R.string.notifications_system_description), { onEvent(NotificationsEvent.OpenSystemSettings) })
        NoirText(stringResource(R.string.notifications_live), NoirTextRole.Detail, color = NoirColors.Violet)
        NoirNotice(stringResource(R.string.notifications_gated), warning = false)
        NoirSettingSwitch(stringResource(R.string.notifications_depth), stringResource(R.string.notifications_depth_description), state.preferences.showDepthInStatus, enabled) { onEvent(NotificationsEvent.Update(PreferenceUpdate.ShowDepthInStatus(it))) }

    }
}
