package com.developersbreach.bassnoir.feature.about

import com.developersbreach.bassnoir.core.ui.UiText

data class AboutMetadata(
    val version: String?,
)

data class AboutState(
    val version: UiText,
)
