package com.developersbreach.bassnoir.feature.servicestatus

import com.developersbreach.bassnoir.core.ui.UiText
import com.developersbreach.bassnoir.core.ui.explanation
import com.developersbreach.bassnoir.core.ui.label
import com.developersbreach.bassnoir.core.ui.message
import com.developersbreach.bassnoir.production.domain.Attachment
import com.developersbreach.bassnoir.production.domain.Availability
import com.developersbreach.bassnoir.production.domain.NativeControl
import com.developersbreach.bassnoir.production.domain.NativeEnabled
import com.developersbreach.bassnoir.production.domain.PlaybackFailure
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.PlaybackState
import com.developersbreach.bassnoir.production.domain.PlaybackStatus
import com.developersbreach.bassnoir.production.domain.RequestRecovery

internal fun PlaybackState.toServiceStatus(): ServiceStatusState {
    return ServiceStatusState(
        status = status.label(),
        request = (
            if (request == PlaybackRequest.Awakened) {
                PlaybackStatus.Awakened
            } else {
                PlaybackStatus.Dormant
            }
        ).label(),
        requestedDepth = requestedDepth,
        attachmentAvailability = processing.availability.explanation(),
        failure = processing.failure?.message(),
        preferenceFailure = (preferenceFailure ?: requestPreferenceFailure)?.message(),
        showAppliedDepth = processing.failure == PlaybackFailure.DepthWriteFailed,
        appliedDepth = processing.actualDepth,
        route = expectedRoute.label(),
        attachment = UiText.Resource(
            id = when (processing.attachment) {
                Attachment.Unknown -> R.string.status_evidence_unknown
                Attachment.Checking -> R.string.status_evidence_checking
                Attachment.Detached -> R.string.status_evidence_detached
                Attachment.Attached -> R.string.status_evidence_attached
            },
        ),
        control = UiText.Resource(
            id = when (processing.control) {
                NativeControl.Unknown -> R.string.status_evidence_unknown
                NativeControl.Held -> R.string.status_evidence_held
                NativeControl.Lost -> R.string.status_evidence_lost
            },
        ),
        nativeEnabled = UiText.Resource(
            id = when (processing.enabled) {
                NativeEnabled.Unknown -> R.string.status_evidence_unknown
                NativeEnabled.Enabled -> R.string.status_evidence_enabled
                NativeEnabled.Disabled -> R.string.status_evidence_disabled
            },
        ),
        recovery = UiText.Resource(
            id = when (requestRecovery) {
                RequestRecovery.CanCancel -> if (processing.availability == Availability.Available) {
                    R.string.status_recovery_cancel_supported
                } else {
                    R.string.status_recovery_cancel
                }

                RequestRecovery.CanRequest -> if (processing.availability == Availability.Available) {
                    R.string.status_recovery_request_supported
                } else {
                    R.string.status_recovery_request
                }

                RequestRecovery.AwaitingCleanup -> R.string.status_recovery_pending

                RequestRecovery.CleanupFailed -> R.string.status_recovery_failed
            },
        ),
        canDisable = request == PlaybackRequest.Awakened,
    )
}
