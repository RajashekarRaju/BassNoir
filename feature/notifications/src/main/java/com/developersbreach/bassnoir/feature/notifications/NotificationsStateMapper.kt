package com.developersbreach.bassnoir.feature.notifications

import com.developersbreach.bassnoir.core.datastore.AppPreferenceRead
import com.developersbreach.bassnoir.core.ui.UiText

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

internal fun NotificationsDeliveryFailure.message(): UiText {
    return UiText.Resource(
        id = when (this) {
            NotificationsDeliveryFailure.Access -> R.string.notifications_access_failed
            NotificationsDeliveryFailure.Preferences -> R.string.notifications_preferences_failed
            NotificationsDeliveryFailure.Publish -> R.string.notifications_publish_failed
            NotificationsDeliveryFailure.Cancel -> R.string.notifications_cancel_failed
        },
    )
}
