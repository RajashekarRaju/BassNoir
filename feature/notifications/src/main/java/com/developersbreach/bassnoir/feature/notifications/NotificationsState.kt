package com.developersbreach.bassnoir.feature.notifications

import com.developersbreach.bassnoir.core.datastore.AppPreferences
import com.developersbreach.bassnoir.core.datastore.PreferenceFailure
import com.developersbreach.bassnoir.core.ui.UiText
import com.developersbreach.bassnoir.core.ui.message

data class NotificationsState(
    val preferences: AppPreferences = AppPreferences(),
    val permissionEnabled: Boolean = false,
    val systemFailure: UiText? = null,
    val loading: Boolean = true,
    val saving: Boolean = false,
    val readFailure: PreferenceFailure? = null,
    val writeFailure: PreferenceFailure? = null,
) {

    val failure: UiText? get() = (readFailure ?: writeFailure)?.message()
    val canRetry: Boolean get() = (readFailure ?: writeFailure)?.canRetryStorage == true
    val canEdit: Boolean get() = !loading && !saving && readFailure == null &&
        writeFailure != PreferenceFailure.Corruption
}
