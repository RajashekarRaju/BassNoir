package com.developersbreach.bassnoir.feature.onboarding

import com.developersbreach.bassnoir.core.datastore.PreferenceFailure
import com.developersbreach.bassnoir.core.ui.UiText

internal fun OnboardingState.afterCompletion(
    failure: PreferenceFailure?,
): OnboardingState {
    return copy(
        canRetry = failure?.canRetryStorage != false,
        saving = false,
        completed = failure == null,
        failure = failure?.let {
            UiText.Resource(
                id = if (it == PreferenceFailure.Corruption) {
                    R.string.onboarding_storage_corrupt
                } else {
                    R.string.onboarding_storage_error
                },
            )
        },
    )
}

/** Rationale=false alone never establishes permanent denial. Snapshots are authoritative on refresh. */
internal fun OnboardingNotificationSnapshot.toNotificationAccess(): OnboardingNotificationAccess {
    return when {
        !permissionFlowAvailable -> {
            OnboardingNotificationAccess.Unavailable
        }

        !runtimePermissionRequired -> {
            if (appEnabled && channelEnabled) {
                OnboardingNotificationAccess.LegacyEnabled
            } else {
                OnboardingNotificationAccess.LegacyBlocked
            }
        }

        granted -> {
            if (appEnabled && channelEnabled) {
                OnboardingNotificationAccess.Granted
            } else {
                OnboardingNotificationAccess.SettingsRequired
            }
        }

        !channelEnabled || revokedByPolicy || (denialConfirmed && !shouldShowRationale) -> {
            OnboardingNotificationAccess.SettingsRequired
        }

        shouldShowRationale -> {
            OnboardingNotificationAccess.Denied
        }

        requestedBefore -> {
            OnboardingNotificationAccess.Dismissed
        }

        else -> {
            OnboardingNotificationAccess.NotRequested
        }
    }
}

internal fun OnboardingNotificationAccess.primaryLabel(): Int {
    return when (this) {
        OnboardingNotificationAccess.NotRequested -> {
            R.string.onboarding_allow_notifications
        }

        OnboardingNotificationAccess.Denied, OnboardingNotificationAccess.Dismissed,
        OnboardingNotificationAccess.SettingsRequired, OnboardingNotificationAccess.LegacyBlocked,
        -> {
            R.string.onboarding_without_notifications
        }

        else -> {
            R.string.onboarding_continue
        }
    }
}

internal fun OnboardingNotificationAccess.secondaryLabel(): Int? {
    return when (this) {
        OnboardingNotificationAccess.NotRequested -> {
            R.string.onboarding_not_now
        }

        OnboardingNotificationAccess.Denied, OnboardingNotificationAccess.Dismissed -> {
            R.string.onboarding_allow_notifications
        }

        OnboardingNotificationAccess.SettingsRequired, OnboardingNotificationAccess.LegacyBlocked -> {
            R.string.onboarding_notification_settings
        }

        else -> {
            null
        }
    }
}

internal fun OnboardingNotificationAccess.primaryAction(): OnboardingNotificationAction {
    return if (this == OnboardingNotificationAccess.NotRequested) {
        OnboardingNotificationAction.Request
    } else {
        OnboardingNotificationAction.Continue
    }
}

internal fun OnboardingNotificationAccess.secondaryAction(): OnboardingNotificationAction {
    return when (this) {
        OnboardingNotificationAccess.Denied, OnboardingNotificationAccess.Dismissed -> {
            OnboardingNotificationAction.Request
        }

        OnboardingNotificationAccess.SettingsRequired, OnboardingNotificationAccess.LegacyBlocked -> {
            OnboardingNotificationAction.Settings
        }

        else -> {
            OnboardingNotificationAction.Continue
        }
    }
}

internal fun OnboardingNotificationAccess.description(): Int {
    return when (this) {
        OnboardingNotificationAccess.Unavailable -> {
            R.string.onboarding_notifications_body
        }

        OnboardingNotificationAccess.NotRequested -> {
            R.string.onboarding_notifications_optional
        }

        OnboardingNotificationAccess.Granted, OnboardingNotificationAccess.LegacyEnabled -> {
            R.string.onboarding_notifications_enabled
        }

        OnboardingNotificationAccess.Denied -> {
            R.string.onboarding_notifications_denied
        }

        OnboardingNotificationAccess.Dismissed -> {
            R.string.onboarding_notifications_dismissed
        }

        OnboardingNotificationAccess.SettingsRequired, OnboardingNotificationAccess.LegacyBlocked -> {
            R.string.onboarding_notifications_blocked
        }
    }
}
