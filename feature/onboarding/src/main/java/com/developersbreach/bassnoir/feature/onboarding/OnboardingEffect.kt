package com.developersbreach.bassnoir.feature.onboarding

/** Acknowledged immediately before the host action; never persisted or replayed on process startup. */
sealed interface OnboardingEffect {
    data object RequestNotifications : OnboardingEffect

    data object OpenNotificationSettings : OnboardingEffect

    data object Continue : OnboardingEffect
}
