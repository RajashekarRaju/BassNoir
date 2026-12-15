package com.developersbreach.bassnoir.feature.notifications

import com.developersbreach.bassnoir.core.datastore.AppPreferences
import com.developersbreach.bassnoir.core.datastore.PreferenceFailure
import com.developersbreach.bassnoir.core.ui.UiText
import com.developersbreach.bassnoir.core.ui.message

data class NotificationsState(
    val preferences: AppPreferences = AppPreferences(),
    val delivery: NotificationsDeliveryState = NotificationsDeliveryState(),
    val systemFailure: UiText? = null,
    val loading: Boolean = true,
    val saving: Boolean = false,
    val readFailure: PreferenceFailure? = null,
    val writeFailure: PreferenceFailure? = null,
) {

    val permissionEnabled: Boolean get() = delivery.permissionEnabled
    val liveDescription: Int
        get() = if (delivery.dismissed) {
            R.string.notifications_closed
        } else {
            R.string.notifications_live_body
        }
    val failure: UiText? get() = (readFailure ?: writeFailure)?.message() ?: delivery.failure?.message()
    val canRetry: Boolean get() = (readFailure ?: writeFailure)?.canRetryStorage ?: (delivery.failure != null)
    val canEdit: Boolean get() = !loading && !saving && readFailure == null &&
        writeFailure != PreferenceFailure.Corruption
}
