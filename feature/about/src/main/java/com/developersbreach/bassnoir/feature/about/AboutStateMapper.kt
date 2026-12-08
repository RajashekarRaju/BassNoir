package com.developersbreach.bassnoir.feature.about

import com.developersbreach.bassnoir.core.ui.UiText

internal fun AboutMetadata.toAboutState(): AboutState {
    val label = version?.let(UiText::External) ?: UiText.Resource(id = R.string.about_version_unavailable)
    return AboutState(version = label)
}
