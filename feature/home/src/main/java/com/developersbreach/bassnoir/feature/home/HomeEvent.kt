package com.developersbreach.bassnoir.feature.home

internal sealed interface HomeEvent {
    data object ToggleRequest : HomeEvent
    data class ChangeDepth(val percent: Int) : HomeEvent
    data object OpenServiceStatus : HomeEvent
}
