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
    preferenceFailure = (preferenceFailure ?: requestPreferenceFailure)?.message(),
    showAppliedDepth = processing.failure == PlaybackFailure.DepthWriteFailed,
    appliedDepth = processing.actualDepth,
    route = expectedRoute.label(),
    attachment = com.developersbreach.bassnoir.core.ui.UiText.Resource(when (processing.attachment) {
        com.developersbreach.bassnoir.production.domain.Attachment.Unknown -> R.string.status_evidence_unknown
        com.developersbreach.bassnoir.production.domain.Attachment.Checking -> R.string.status_evidence_checking
        com.developersbreach.bassnoir.production.domain.Attachment.Detached -> R.string.status_evidence_detached
        com.developersbreach.bassnoir.production.domain.Attachment.Attached -> R.string.status_evidence_attached
    }),
    control = com.developersbreach.bassnoir.core.ui.UiText.Resource(when (processing.control) {
        com.developersbreach.bassnoir.production.domain.NativeControl.Unknown -> R.string.status_evidence_unknown
        com.developersbreach.bassnoir.production.domain.NativeControl.Held -> R.string.status_evidence_held
        com.developersbreach.bassnoir.production.domain.NativeControl.Lost -> R.string.status_evidence_lost
    }),
    nativeEnabled = com.developersbreach.bassnoir.core.ui.UiText.Resource(when (processing.enabled) {
        com.developersbreach.bassnoir.production.domain.NativeEnabled.Unknown -> R.string.status_evidence_unknown
        com.developersbreach.bassnoir.production.domain.NativeEnabled.Enabled -> R.string.status_evidence_enabled
        com.developersbreach.bassnoir.production.domain.NativeEnabled.Disabled -> R.string.status_evidence_disabled
    }),
    recovery = com.developersbreach.bassnoir.core.ui.UiText.Resource(when (requestRecovery) {
        com.developersbreach.bassnoir.production.domain.RequestRecovery.CanCancel -> R.string.status_recovery_cancel
        com.developersbreach.bassnoir.production.domain.RequestRecovery.CanRequest -> R.string.status_recovery_request
        com.developersbreach.bassnoir.production.domain.RequestRecovery.AwaitingCleanup -> R.string.status_recovery_pending
        com.developersbreach.bassnoir.production.domain.RequestRecovery.CleanupFailed -> R.string.status_recovery_failed
    }),
    canDisable = request == PlaybackRequest.Awakened,
)
