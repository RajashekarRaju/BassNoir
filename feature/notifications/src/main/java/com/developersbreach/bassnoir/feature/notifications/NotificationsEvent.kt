package com.developersbreach.bassnoir.feature.notifications

import com.developersbreach.bassnoir.core.datastore.PreferenceUpdate
import com.developersbreach.bassnoir.core.navigation.NoirRoute

sealed interface NotificationsEvent {
    data object OpenSystemSettings : NotificationsEvent

    data class SystemResult(
        val success: Boolean,
    ) : NotificationsEvent

    data class PermissionChanged(
        val enabled: Boolean,
    ) : NotificationsEvent

    data object Retry : NotificationsEvent

    data class Update(
        val value: PreferenceUpdate,
    ) : NotificationsEvent

    data class Navigate(
        val destination: NoirRoute,
    ) : NotificationsEvent
}
