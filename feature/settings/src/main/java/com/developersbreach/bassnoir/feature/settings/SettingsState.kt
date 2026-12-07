package com.developersbreach.bassnoir.feature.settings

import com.developersbreach.bassnoir.core.datastore.AppPreferences
import com.developersbreach.bassnoir.core.ui.UiText

data class SettingsState(
    val preferences: AppPreferences = AppPreferences(),
    val loading: Boolean = true,
    val canRetry: Boolean = false,
    val saving: Boolean = false,
    val failure: UiText? = null,
)
