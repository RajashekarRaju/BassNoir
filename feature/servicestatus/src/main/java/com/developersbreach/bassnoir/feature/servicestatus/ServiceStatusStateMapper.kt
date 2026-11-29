package com.developersbreach.bassnoir.feature.servicestatus

import com.developersbreach.bassnoir.core.ui.explanation
import com.developersbreach.bassnoir.core.ui.label
import com.developersbreach.bassnoir.core.ui.message
import com.developersbreach.bassnoir.production.domain.PlaybackFailure
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.PlaybackState
import com.developersbreach.bassnoir.production.domain.PlaybackStatus

internal fun PlaybackState.toServiceStatus() = ServiceStatusState(
    status = status.label(),
    request = (if (request == PlaybackRequest.Awakened) PlaybackStatus.Awakened else PlaybackStatus.Dormant).label(),
    requestedDepth = requestedDepth,
    attachmentAvailability = processing.availability.explanation(),
    failure = processing.failure?.message(),
    preferenceFailure = preferenceFailure?.message(),
    showAppliedDepth = processing.failure == PlaybackFailure.DepthWriteFailed,
    appliedDepth = processing.actualDepth,
    route = expectedRoute.label(),
    canDisable = request == PlaybackRequest.Awakened,
)
