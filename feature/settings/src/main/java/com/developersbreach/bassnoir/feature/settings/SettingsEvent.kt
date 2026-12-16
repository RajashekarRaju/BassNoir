package com.developersbreach.bassnoir.feature.settings

import com.developersbreach.bassnoir.core.datastore.PreferenceUpdate
import com.developersbreach.bassnoir.core.navigation.NoirRoute

sealed interface SettingsEvent {
    data object Retry : SettingsEvent

    data class Update(
        val value: PreferenceUpdate,
    ) : SettingsEvent

    data class Navigate(
        val destination: NoirRoute,
    ) : SettingsEvent
}
