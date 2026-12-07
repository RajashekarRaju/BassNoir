package com.developersbreach.bassnoir.feature.notifications

import com.developersbreach.bassnoir.core.datastore.AppPreferences
import com.developersbreach.bassnoir.core.ui.UiText

data class NotificationsState(
    val preferences: AppPreferences = AppPreferences(),
    val permissionEnabled: Boolean = false,
    val systemFailure: UiText? = null,
    val loading: Boolean = true,
    val canRetry: Boolean = false,
    val saving: Boolean = false,
    val failure: UiText? = null,
)
