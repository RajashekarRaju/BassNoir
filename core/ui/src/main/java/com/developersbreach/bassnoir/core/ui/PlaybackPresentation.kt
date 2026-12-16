package com.developersbreach.bassnoir.core.ui

import com.developersbreach.bassnoir.core.datastore.PreferenceFailure
import com.developersbreach.bassnoir.production.domain.Availability
import com.developersbreach.bassnoir.production.domain.ExpectedRoute
import com.developersbreach.bassnoir.production.domain.PlaybackFailure
import com.developersbreach.bassnoir.production.domain.PlaybackStatus

fun PlaybackStatus.label(): UiText.Resource {
    return UiText.Resource(
        id = when (this) {
            PlaybackStatus.Dormant -> R.string.status_dormant
            PlaybackStatus.Awakening -> R.string.status_awakening
            PlaybackStatus.Awakened -> R.string.status_awakened
            PlaybackStatus.Waiting -> R.string.status_waiting
            PlaybackStatus.Unavailable -> R.string.status_unavailable
            PlaybackStatus.Releasing -> R.string.status_releasing
            PlaybackStatus.Interrupted -> R.string.status_interrupted
        },
    )
}

fun ExpectedRoute.label(): UiText {
    return when (this) {
        ExpectedRoute.Unknown -> {
            UiText.Resource(id = R.string.route_unknown)
        }

        ExpectedRoute.Multiple -> {
            UiText.Resource(id = R.string.route_multiple)
        }

        is ExpectedRoute.Output -> {
            name
                ?.takeIf(String::isNotBlank)
                ?.let {
                    UiText.External(value = it)
                }
                ?: UiText.Resource(
                    id = when (kind) {
                        ExpectedRoute.Kind.Phone -> {
                            R.string.route_phone
                        }

                        ExpectedRoute.Kind.Speaker -> {
                            R.string.route_speaker
                        }

                        ExpectedRoute.Kind.Headphones -> {
                            if (bluetooth) R.string.route_headphones else R.string.route_wired
                        }

                        ExpectedRoute.Kind.Earbuds -> {
                            R.string.route_earbuds
                        }

                        ExpectedRoute.Kind.Usb -> {
                            R.string.route_usb
                        }

                        ExpectedRoute.Kind.Other -> {
                            if (bluetooth) R.string.route_bluetooth else R.string.route_other
                        }
                    },
                )
        }
    }
}

fun Availability.explanation(): UiText? {
    return when (this) {
        Availability.Unknown, Availability.Available -> null
        Availability.Unavailable -> UiText.Resource(id = R.string.backend_unavailable)
        Availability.Unsupported -> UiText.Resource(id = R.string.backend_unsupported)
    }
}

fun PlaybackFailure.message(): UiText.Resource {
    return UiText.Resource(
        id = when (this) {
            PlaybackFailure.HeadroomUnavailable -> R.string.failure_headroom
            PlaybackFailure.SessionUnavailable -> R.string.failure_session
            PlaybackFailure.MonitoringUnavailable -> R.string.failure_monitoring
            PlaybackFailure.AttachFailed -> R.string.failure_attach
            PlaybackFailure.ControlLost -> R.string.failure_control
            PlaybackFailure.ServiceFailed -> R.string.failure_service
            PlaybackFailure.DepthWriteFailed -> R.string.failure_depth
            PlaybackFailure.ReleaseFailed -> R.string.failure_release
        },
    )
}

fun PreferenceFailure.message(): UiText.Resource {
    return UiText.Resource(
        id = when (this) {
            PreferenceFailure.Read -> R.string.preference_error_read
            PreferenceFailure.Write -> R.string.preference_error_write
            PreferenceFailure.Corruption -> R.string.preference_error_corruption
        },
    )
}
