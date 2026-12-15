package com.developersbreach.bassnoir.feature.onboarding

sealed interface OnboardingEvent {
    data object Complete : OnboardingEvent

    data class NotificationObserved(
        val snapshot: OnboardingNotificationSnapshot,
    ) : OnboardingEvent

    data class NotificationResult(
        val snapshot: OnboardingNotificationSnapshot,
    ) : OnboardingEvent

    data class NotificationAction(
        val action: OnboardingNotificationAction,
    ) : OnboardingEvent

    data object EffectHandled : OnboardingEvent

    data object NotificationLaunchFailed : OnboardingEvent
}
