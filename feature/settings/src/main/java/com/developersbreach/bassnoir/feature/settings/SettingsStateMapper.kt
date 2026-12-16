package com.developersbreach.bassnoir.feature.settings

import com.developersbreach.bassnoir.core.datastore.AppPreferenceRead

internal fun AppPreferenceRead.toSettingsState(
    previous: SettingsState,
): SettingsState {
    return when (this) {
        is AppPreferenceRead.Available -> {
            previous.copy(preferences = value, loading = false, readFailure = null)
        }

        is AppPreferenceRead.Failed -> {
            previous.copy(loading = false, readFailure = failure)
        }
    }
}
