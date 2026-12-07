package com.developersbreach.bassnoir.feature.compatibility
import com.developersbreach.bassnoir.core.ui.label
import com.developersbreach.bassnoir.production.domain.PlaybackState
internal fun PlaybackState.toCompatibilityState() = CompatibilityState(status.label(), expectedRoute.label())
