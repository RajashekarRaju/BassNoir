package com.developersbreach.bassnoir.feature.onboarding

import com.developersbreach.bassnoir.core.ui.UiText

enum class OnboardingStep {
    Welcome,
    Compatibility,
    Permissions,
    Ready,
}

data class OnboardingState(
    val step: OnboardingStep,
    val notificationAccess: OnboardingNotificationAccess = OnboardingNotificationAccess.Unavailable,
    val notificationBusy: Boolean = false,
    val notificationEffect: OnboardingEffect? = null,
    val canRetry: Boolean = true,
    val saving: Boolean = false,
    val completed: Boolean = false,
    val failure: UiText? = null,
)
