package com.developersbreach.bassnoir.feature.about

import com.developersbreach.bassnoir.core.ui.UiText
internal fun AboutMetadata.toAboutState() = AboutState(version?.let(UiText::External) ?: UiText.Resource(R.string.about_version_unavailable))
