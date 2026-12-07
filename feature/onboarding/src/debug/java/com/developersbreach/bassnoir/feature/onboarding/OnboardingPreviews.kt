package com.developersbreach.bassnoir.feature.onboarding
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.developersbreach.bassnoir.feature.onboarding.screen.OnboardingScreen

@Preview(name = "onboard_welcome", widthDp = 390, heightDp = 844)
@Composable
fun OnboardingWelcomePreview() {
    OnboardingScreen(OnboardingState(OnboardingStep.Welcome), back = {}, next = {})
}

@Preview(name = "onboard_compatibility", widthDp = 390, heightDp = 844)
@Composable
fun OnboardingCompatibilityPreview() {
    OnboardingScreen(OnboardingState(OnboardingStep.Compatibility), back = {}, next = {})
}

@Preview(name = "onboard_permissions", widthDp = 390, heightDp = 844)
@Composable
fun OnboardingPermissionsPreview() {
    OnboardingScreen(OnboardingState(OnboardingStep.Permissions), back = {}, next = {})
}

@Preview(name = "onboard_ready", widthDp = 390, heightDp = 844)
@Composable
fun OnboardingReadyPreview() {
    OnboardingScreen(OnboardingState(OnboardingStep.Ready), back = {}, next = {})
}
