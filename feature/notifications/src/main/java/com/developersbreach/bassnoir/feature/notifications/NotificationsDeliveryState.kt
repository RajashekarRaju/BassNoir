package com.developersbreach.bassnoir.feature.notifications

enum class NotificationsDeliveryFailure {
    Access,
    Preferences,
    Publish,
    Cancel,
}

data class NotificationsDeliveryState(
    val permissionEnabled: Boolean = false,
    val published: Boolean = false,
    val dismissed: Boolean = false,
    val failure: NotificationsDeliveryFailure? = null,
)
