package com.developersbreach.bassnoir.feature.onboarding

sealed interface OnboardingEvent {
    data object Complete : OnboardingEvent
}
