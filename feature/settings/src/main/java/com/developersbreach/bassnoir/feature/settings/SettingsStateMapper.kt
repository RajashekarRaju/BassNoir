package com.developersbreach.bassnoir.feature.settings

import com.developersbreach.bassnoir.core.datastore.AppPreferenceRead
import com.developersbreach.bassnoir.core.ui.message

internal fun AppPreferenceRead.toSettingsState(
    previous: SettingsState,
): SettingsState {
    return when (this) {
        is AppPreferenceRead.Available -> {
            previous.copy(preferences = value, loading = false)
        }

        is AppPreferenceRead.Failed -> {
            previous.copy(loading = false, failure = failure.message(), canRetry = failure.canRetryStorage)
        }
    }
}
