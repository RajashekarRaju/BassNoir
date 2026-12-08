package com.developersbreach.bassnoir.feature.home

internal sealed interface HomeEvent {
    data object FinishDepth : HomeEvent

    data object RetryPreferences : HomeEvent

    data object ToggleRequest : HomeEvent

    data class ChangeDepth(
        val percent: Int,
    ) : HomeEvent

    data object OpenSettings : HomeEvent

    data object OpenAbout : HomeEvent

    data object OpenServiceStatus : HomeEvent
}
