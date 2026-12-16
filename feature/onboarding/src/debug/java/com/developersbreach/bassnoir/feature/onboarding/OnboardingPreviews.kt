package com.developersbreach.bassnoir.feature.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.developersbreach.bassnoir.feature.onboarding.screen.OnboardingScreen

@Preview(name = "onboard_welcome", widthDp = 390, heightDp = 844)
@Composable
fun OnboardingWelcomePreview() {
    OnboardingScreen(state = OnboardingState(step = OnboardingStep.Welcome), back = {}, next = {})
}

@Preview(name = "onboard_compatibility", widthDp = 390, heightDp = 844)
@Composable
fun OnboardingCompatibilityPreview() {
    OnboardingScreen(state = OnboardingState(step = OnboardingStep.Compatibility), back = {}, next = {})
}

@Preview(name = "onboard_permissions", widthDp = 390, heightDp = 844)
@Composable
fun OnboardingPermissionsPreview() {
    OnboardingScreen(state = OnboardingState(step = OnboardingStep.Permissions), back = {}, next = {})
}

@Preview(name = "onboard_ready", widthDp = 390, heightDp = 844)
@Composable
fun OnboardingReadyPreview() {
    OnboardingScreen(state = OnboardingState(step = OnboardingStep.Ready), back = {}, next = {})
}

@Preview(name = "onboard_permissions", group = "Permission fixture / NotRequested", widthDp = 390, heightDp = 844)
@Composable
fun OnboardingPermissionsNotRequestedPreview() {
    OnboardingScreen(
        state = OnboardingState(
            step = OnboardingStep.Permissions,
            notificationAccess = OnboardingNotificationAccess.NotRequested,
        ),
        back = {},
        next = {},
    )
}

@Preview(name = "onboard_permissions", group = "Permission fixture / Granted", widthDp = 390, heightDp = 844)
@Composable
fun OnboardingPermissionsGrantedPreview() {
    OnboardingScreen(
        state = OnboardingState(
            step = OnboardingStep.Permissions,
            notificationAccess = OnboardingNotificationAccess.Granted,
        ),
        back = {},
        next = {},
    )
}

@Preview(name = "onboard_permissions", group = "Permission fixture / Denied", widthDp = 390, heightDp = 844)
@Composable
fun OnboardingPermissionsDeniedPreview() {
    OnboardingScreen(
        state = OnboardingState(
            step = OnboardingStep.Permissions,
            notificationAccess = OnboardingNotificationAccess.Denied,
        ),
        back = {},
        next = {},
    )
}

@Preview(name = "onboard_permissions", group = "Permission fixture / SettingsRequired", widthDp = 390, heightDp = 844)
@Composable
fun OnboardingPermissionsSettingsRequiredPreview() {
    OnboardingScreen(
        state = OnboardingState(
            step = OnboardingStep.Permissions,
            notificationAccess = OnboardingNotificationAccess.SettingsRequired,
        ),
        back = {},
        next = {},
    )
}

@Preview(name = "onboard_permissions", group = "Permission fixture / LegacyEnabled", widthDp = 390, heightDp = 844)
@Composable
fun OnboardingPermissionsLegacyEnabledPreview() {
    OnboardingScreen(
        state = OnboardingState(
            step = OnboardingStep.Permissions,
            notificationAccess = OnboardingNotificationAccess.LegacyEnabled,
        ),
        back = {},
        next = {},
    )
}

@Preview(name = "onboard_permissions", group = "Permission fixture / LegacyBlocked", widthDp = 390, heightDp = 844)
@Composable
fun OnboardingPermissionsLegacyBlockedPreview() {
    OnboardingScreen(
        state = OnboardingState(
            step = OnboardingStep.Permissions,
            notificationAccess = OnboardingNotificationAccess.LegacyBlocked,
        ),
        back = {},
        next = {},
    )
}

@Preview(
    name = "onboard_permissions",
    group = "Permission fixture / LiveStatusUnavailable",
    widthDp = 390,
    heightDp = 844,
)
@Composable
fun OnboardingPermissionsLiveStatusUnavailablePreview() {
    OnboardingScreen(
        state = OnboardingState(
            step = OnboardingStep.Permissions,
            notificationAccess = OnboardingNotificationAccess.Unavailable,
        ),
        back = {},
        next = {},
    )
}

@Preview(
    name = "onboard_permissions",
    group = "Permission fixture / compact_large_text",
    widthDp = 320,
    heightDp = 480,
    fontScale = 2f,
)
@Preview(name = "onboard_permissions", group = "Permission fixture / rtl", widthDp = 390, heightDp = 844, locale = "ar")
@Preview(
    name = "onboard_permissions",
    group = "Permission fixture / long_text_landscape",
    widthDp = 640,
    heightDp = 360,
    locale = "de",
    fontScale = 1.5f,
)
@Composable
fun OnboardingPermissionsAccessiblePreview() {
    OnboardingScreen(
        state = OnboardingState(
            step = OnboardingStep.Permissions,
            notificationAccess = OnboardingNotificationAccess.SettingsRequired,
        ),
        back = {},
        next = {},
    )
}
