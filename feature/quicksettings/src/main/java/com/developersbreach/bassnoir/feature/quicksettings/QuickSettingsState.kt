package com.developersbreach.bassnoir.feature.quicksettings

import com.developersbreach.bassnoir.core.ui.UiText

data class QuickSettingsState(
    val adding: Boolean = false,
    val tileResult: UiText? = null,
)
