package com.developersbreach.bassnoir.feature.notifications

import com.developersbreach.bassnoir.core.datastore.AppPreferenceRead
import com.developersbreach.bassnoir.core.ui.message

internal fun AppPreferenceRead.toNotificationsState(
    previous: NotificationsState,
): NotificationsState {
    return when (this) {
        is AppPreferenceRead.Available -> {
            previous.copy(preferences = value, loading = false)
        }

        is AppPreferenceRead.Failed -> {
            previous.copy(loading = false, failure = failure.message(), canRetry = failure.canRetryStorage)
        }
    }
}
