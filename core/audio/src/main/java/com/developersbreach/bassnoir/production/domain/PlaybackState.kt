package com.developersbreach.bassnoir.production.domain

import com.developersbreach.bassnoir.core.datastore.DepthPreferences
import com.developersbreach.bassnoir.core.datastore.PreferenceFailure

enum class PlaybackRequest {
    Dormant,
    Awakened,
}

enum class Availability {
    Unknown,
    Available,
    Unavailable,
    Unsupported,
}

enum class Attachment {
    Unknown,
    Checking,
    Detached,
    Attached,
}

enum class NativeControl {
    Unknown,
    Held,
    Lost,
}

enum class NativeEnabled {
    Unknown,
    Disabled,
    Enabled,
}

enum class DepthCapability {
    Unknown,
    Adjustable,
    Fixed,
}

enum class PlaybackFailure {
    SessionUnavailable,
    HeadroomUnavailable,
    MonitoringUnavailable,
    AttachFailed,
    ControlLost,
    ServiceFailed,
    DepthWriteFailed,
    ReleaseFailed,
}

sealed interface ExpectedRoute {
    data object Unknown : ExpectedRoute

    data object Multiple : ExpectedRoute

    data class Output(
        val kind: Kind,
        val name: String?,
        val bluetooth: Boolean,
    ) : ExpectedRoute

    enum class Kind {
        Phone,
        Speaker,
        Headphones,
        Earbuds,
        Usb,
        Other,
    }
}

data class ProcessingEvidence(
    val generation: Long = 0,
    val availability: Availability = Availability.Unknown,
    val attachment: Attachment = Attachment.Unknown,
    val control: NativeControl = NativeControl.Unknown,
    val enabled: NativeEnabled = NativeEnabled.Unknown,
    val depthCapability: DepthCapability = DepthCapability.Unknown,
    val actualDepth: Int? = null,
    val failure: PlaybackFailure? = null,
)

enum class PreferenceInitialization {
    Loading,
    Ready,
    Failed,
}

enum class RequestRecovery {
    CanRequest,
    CanCancel,
    AwaitingCleanup,
    CleanupFailed,
}

internal val ProcessingEvidence.cleanupConfirmed: Boolean
    get() =
        attachment == Attachment.Detached && enabled == NativeEnabled.Disabled &&
            control != NativeControl.Held && failure != PlaybackFailure.ReleaseFailed

enum class PlaybackStatus {
    Dormant,
    Awakening,
    Awakened,
    Waiting,
    Unavailable,
    Releasing,
    Interrupted,
}

data class PlaybackState(
    val request: PlaybackRequest = PlaybackRequest.Dormant,
    val requestedDepth: Int = DepthPreferences.DefaultDepth,
    val processing: ProcessingEvidence = ProcessingEvidence(),
    val expectedRoute: ExpectedRoute = ExpectedRoute.Unknown,
    val releaseRequested: Boolean = false,
    val preferenceFailure: PreferenceFailure? = null,
    val preferenceInitialization: PreferenceInitialization = PreferenceInitialization.Ready,
    val requestPreferenceFailure: PreferenceFailure? = null,
    val pendingRequest: PlaybackRequest? = null,
    val cleanupVerificationSupported: Boolean = false,
    val monitoringPermissionRequired: Boolean = false,
) {

    val canVerifyCleanup: Boolean
        get() = cleanupVerificationSupported && request == PlaybackRequest.Dormant &&
            requestRecovery == RequestRecovery.CleanupFailed && processing.attachment != Attachment.Checking

    private val cleanupUncertain: Boolean
        get() =
            processing.attachment == Attachment.Attached || processing.enabled == NativeEnabled.Enabled ||
                processing.control == NativeControl.Held ||
                (releaseRequested && !processing.cleanupConfirmed)

    val requestRecovery: RequestRecovery
        get() =
            when {
                request == PlaybackRequest.Awakened -> RequestRecovery.CanCancel
                processing.failure == PlaybackFailure.ReleaseFailed -> RequestRecovery.CleanupFailed
                cleanupUncertain -> RequestRecovery.AwaitingCleanup
                else -> RequestRecovery.CanRequest
            }

    val status: PlaybackStatus
        get() =
            when {
                processing.failure == PlaybackFailure.ReleaseFailed -> {
                    PlaybackStatus.Interrupted
                }

                request == PlaybackRequest.Dormant && cleanupUncertain -> {
                    PlaybackStatus.Releasing
                }

                request == PlaybackRequest.Dormant -> {
                    PlaybackStatus.Dormant
                }

                processing.control == NativeControl.Lost ||
                    processing.failure == PlaybackFailure.ControlLost ||
                    processing.failure == PlaybackFailure.ServiceFailed -> {
                    PlaybackStatus.Interrupted
                }

                processing.availability == Availability.Unavailable ||
                    processing.availability == Availability.Unsupported ||
                    processing.failure == PlaybackFailure.AttachFailed -> {
                    PlaybackStatus.Unavailable
                }

                processing.failure == PlaybackFailure.HeadroomUnavailable -> {
                    PlaybackStatus.Waiting
                }

                processing.availability == Availability.Available &&
                    processing.attachment == Attachment.Attached &&
                    processing.control == NativeControl.Held &&
                    processing.enabled == NativeEnabled.Enabled -> {
                    PlaybackStatus.Awakened
                }

                processing.attachment == Attachment.Checking -> {
                    PlaybackStatus.Awakening
                }

                else -> {
                    PlaybackStatus.Waiting
                }
            }
}
