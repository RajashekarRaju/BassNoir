package com.developersbreach.bassnoir.feature.home

import com.developersbreach.bassnoir.core.designsystem.NoirIcons
import com.developersbreach.bassnoir.core.ui.UiText
import com.developersbreach.bassnoir.core.ui.label
import com.developersbreach.bassnoir.core.ui.message
import com.developersbreach.bassnoir.production.domain.Attachment
import com.developersbreach.bassnoir.production.domain.DepthCapability
import com.developersbreach.bassnoir.production.domain.ExpectedRoute
import com.developersbreach.bassnoir.production.domain.PlaybackFailure
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.PlaybackState
import com.developersbreach.bassnoir.production.domain.PlaybackStatus
import com.developersbreach.bassnoir.production.domain.PreferenceInitialization
import com.developersbreach.bassnoir.production.domain.RequestRecovery

internal fun PlaybackState.toHomeState(): HomeState {
    return HomeState(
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
        canToggle = requestRecovery == RequestRecovery.CanRequest || requestRecovery == RequestRecovery.CanCancel ||
            canVerifyCleanup,
        canVerifyCleanup = canVerifyCleanup,
        showCleanupNotice = request == PlaybackRequest.Dormant && processing.failure == PlaybackFailure.ReleaseFailed &&
            cleanupVerificationSupported,
        depth = requestedDepth,
        fixedDepth = processing.depthCapability == DepthCapability.Fixed,
        route = expectedRoute.toSignalPath(),
        failure = if (request == PlaybackRequest.Dormant && processing.failure == PlaybackFailure.ReleaseFailed &&
            cleanupVerificationSupported
        ) {
            UiText.Resource(
                id = if (processing.attachment == Attachment.Checking) {
                    R.string.home_cleanup_checking
                } else {
                    R.string.home_cleanup_blocked
                },
            )
        } else {
            processing.failure?.message()
        },
        preferenceFailure = (preferenceFailure ?: requestPreferenceFailure)?.message(),
        canRetryPreferences =
            preferenceFailure?.canRetryStorage == true || requestPreferenceFailure?.canRetryStorage == true,
        restoringPreferences = preferenceInitialization == PreferenceInitialization.Loading,
    )
}

internal fun ExpectedRoute.toSignalPath(): SignalPathState {
    val output = this as? ExpectedRoute.Output
    val icon = when (output?.kind) {
        ExpectedRoute.Kind.Phone -> NoirIcons.Phone
        ExpectedRoute.Kind.Speaker -> NoirIcons.Speaker
        ExpectedRoute.Kind.Headphones -> NoirIcons.Headphones
        ExpectedRoute.Kind.Earbuds -> NoirIcons.Buds
        ExpectedRoute.Kind.Usb -> NoirIcons.Usb
        ExpectedRoute.Kind.Other, null -> NoirIcons.Wave
    }
    return SignalPathState(
        name = label(),
        deviceIcon = icon,
        bluetooth = output?.bluetooth == true,
        unknown = this == ExpectedRoute.Unknown,
    )
}
