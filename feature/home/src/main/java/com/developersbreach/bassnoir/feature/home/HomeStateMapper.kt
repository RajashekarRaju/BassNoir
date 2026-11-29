package com.developersbreach.bassnoir.feature.home

import com.developersbreach.bassnoir.core.ui.label
import com.developersbreach.bassnoir.core.ui.message
import com.developersbreach.bassnoir.production.domain.DepthCapability
import com.developersbreach.bassnoir.production.domain.ExpectedRoute
import com.developersbreach.bassnoir.production.domain.PlaybackFailure
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.PlaybackState
import com.developersbreach.bassnoir.production.domain.PlaybackStatus

// The existing store has no authorization to restart after uncertain cleanup.
// Keep cancelling an on request available, and leave retry policy to a later domain review.
internal fun PlaybackState.canToggleFromHome() = request == PlaybackRequest.Awakened ||
    (status != PlaybackStatus.Releasing && processing.failure != PlaybackFailure.ReleaseFailed)

internal fun PlaybackState.toHomeState() = HomeState(
    label = status.label(),
    visual = when (status) {
        PlaybackStatus.Dormant -> HeroVisual.Dormant
        PlaybackStatus.Awakening -> HeroVisual.Awakening
        PlaybackStatus.Awakened -> HeroVisual.Awakened
        PlaybackStatus.Waiting -> HeroVisual.Waiting
        PlaybackStatus.Unavailable -> HeroVisual.Unavailable
        PlaybackStatus.Releasing -> HeroVisual.Releasing
        PlaybackStatus.Interrupted -> HeroVisual.Interrupted
    },
    requested = request == PlaybackRequest.Awakened,
    canToggle = canToggleFromHome(),
    depth = requestedDepth,
    fixedDepth = processing.depthCapability == DepthCapability.Fixed,
    route = expectedRoute.toSignalPath(),
    failure = processing.failure?.message(),
)

internal fun ExpectedRoute.toSignalPath(): SignalPathState {
    val output = this as? ExpectedRoute.Output
    val icon = when (output?.kind) {
        ExpectedRoute.Kind.Phone -> R.drawable.noir_phone
        ExpectedRoute.Kind.Speaker -> R.drawable.noir_speaker
        ExpectedRoute.Kind.Headphones -> R.drawable.noir_headphones
        ExpectedRoute.Kind.Earbuds -> R.drawable.noir_buds
        ExpectedRoute.Kind.Usb -> R.drawable.noir_usb
        ExpectedRoute.Kind.Other, null -> R.drawable.noir_wave
    }
    return SignalPathState(label(), icon, output?.bluetooth == true, this == ExpectedRoute.Unknown)
}
