package com.developersbreach.bassnoir.feature.notifications

import com.developersbreach.bassnoir.core.datastore.AppPreferenceRead

internal fun AppPreferenceRead.toNotificationsState(
    previous: NotificationsState,
): NotificationsState {
    return when (this) {
        is AppPreferenceRead.Available -> {
            previous.copy(preferences = value, loading = false, readFailure = null)
        }

        is AppPreferenceRead.Failed -> {
            previous.copy(loading = false, readFailure = failure)
        }
    }
}
