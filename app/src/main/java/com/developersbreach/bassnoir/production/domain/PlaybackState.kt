package com.developersbreach.bassnoir.production.domain

internal enum class PlaybackRequest { Dormant, Awakened }
internal enum class Availability { Unknown, Available, Unavailable, Unsupported }
internal enum class Attachment { Unknown, Checking, Detached, Attached }
internal enum class NativeControl { Unknown, Held, Lost }
internal enum class NativeEnabled { Unknown, Disabled, Enabled }
internal enum class DepthCapability { Unknown, Adjustable, Fixed }
internal enum class PlaybackFailure { AttachFailed, ControlLost, ServiceFailed, DepthWriteFailed, ReleaseFailed }

internal sealed interface ExpectedRoute {
    data object Unknown : ExpectedRoute
    data object Multiple : ExpectedRoute
    data class Output(val kind: Kind, val name: String?, val bluetooth: Boolean) : ExpectedRoute

    enum class Kind { Phone, Speaker, Headphones, Earbuds, Usb, Other }
}

internal data class ProcessingEvidence(
    val generation: Long = 0,
    val availability: Availability = Availability.Unknown,
    val attachment: Attachment = Attachment.Unknown,
    val control: NativeControl = NativeControl.Unknown,
    val enabled: NativeEnabled = NativeEnabled.Unknown,
    val depthCapability: DepthCapability = DepthCapability.Unknown,
    val actualDepth: Int? = null,
    val failure: PlaybackFailure? = null,
)

internal enum class PlaybackStatus { Dormant, Awakening, Awakened, Waiting, Unavailable, Releasing, Interrupted }

internal data class PlaybackState(
    val request: PlaybackRequest = PlaybackRequest.Dormant,
    val requestedDepth: Int = 65,
    val processing: ProcessingEvidence = ProcessingEvidence(),
    val expectedRoute: ExpectedRoute = ExpectedRoute.Unknown,
    val releaseRequested: Boolean = false,
) {
    val status: PlaybackStatus
        get() = when {
            processing.failure == PlaybackFailure.ReleaseFailed -> PlaybackStatus.Interrupted
            request == PlaybackRequest.Dormant && releaseRequested &&
                (processing.attachment != Attachment.Detached || processing.enabled != NativeEnabled.Disabled) ->
                PlaybackStatus.Releasing
            request == PlaybackRequest.Dormant -> PlaybackStatus.Dormant
            processing.control == NativeControl.Lost ||
                processing.failure == PlaybackFailure.ControlLost ||
                processing.failure == PlaybackFailure.ServiceFailed -> PlaybackStatus.Interrupted
            processing.availability == Availability.Unavailable ||
                processing.availability == Availability.Unsupported ||
                processing.failure == PlaybackFailure.AttachFailed -> PlaybackStatus.Unavailable
            processing.availability == Availability.Available &&
                processing.attachment == Attachment.Attached &&
                processing.control == NativeControl.Held &&
                processing.enabled == NativeEnabled.Enabled -> PlaybackStatus.Awakened
            processing.attachment == Attachment.Checking -> PlaybackStatus.Awakening
            else -> PlaybackStatus.Waiting
        }
}
