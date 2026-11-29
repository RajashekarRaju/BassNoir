package com.developersbreach.bassnoir.feature.home

import androidx.annotation.DrawableRes
import com.developersbreach.bassnoir.core.ui.UiText

internal enum class HeroVisual { Dormant, Awakening, Awakened, Waiting, Unavailable, Releasing, Interrupted }

internal data class HomeState(
    val label: UiText,
    val visual: HeroVisual,
    val requested: Boolean,
    val canToggle: Boolean,
    val depth: Int,
    val fixedDepth: Boolean,
    val route: SignalPathState,
    val failure: UiText?,
)

internal data class SignalPathState(
    val name: UiText,
    @DrawableRes val deviceIcon: Int,
    val bluetooth: Boolean,
    val unknown: Boolean,
)

internal sealed interface HomeEvent {
    data object ToggleRequest : HomeEvent
    data class ChangeDepth(val percent: Int) : HomeEvent
    data object OpenServiceStatus : HomeEvent
}
