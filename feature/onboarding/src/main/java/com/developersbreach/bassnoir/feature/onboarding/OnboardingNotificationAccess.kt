package com.developersbreach.bassnoir.feature.onboarding

/** Optional notification access is independent of audio attachment and notification publishing. */
enum class OnboardingNotificationAccess {
    Unavailable,
    NotRequested,
    Granted,
    Denied,
    Dismissed,
    SettingsRequired,
    LegacyEnabled,
    LegacyBlocked,
}

data class OnboardingNotificationSnapshot(
    val permissionFlowAvailable: Boolean = false,
    val runtimePermissionRequired: Boolean = true,
    val granted: Boolean = false,
    val appEnabled: Boolean = true,
    val channelEnabled: Boolean = true,
    val requestedBefore: Boolean = false,
    val denialConfirmed: Boolean = false,
    val shouldShowRationale: Boolean = false,
    val revokedByPolicy: Boolean = false,
)
