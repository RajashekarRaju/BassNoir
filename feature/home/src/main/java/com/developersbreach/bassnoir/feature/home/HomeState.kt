package com.developersbreach.bassnoir.feature.home

import androidx.annotation.DrawableRes
import com.developersbreach.bassnoir.core.ui.UiText

internal enum class HeroVisual {
    Dormant,
    Awakening,
    Awakened,
    Waiting,
    Unavailable,
    Releasing,
    Interrupted,
}

internal data class HomeState(
    val label: UiText,
    val visual: HeroVisual,
    val requested: Boolean,
    val canToggle: Boolean,
    val depth: Int,
    val fixedDepth: Boolean,
    val route: SignalPathState,
    val failure: UiText?,
    val preferenceFailure: UiText?,
    val canRetryPreferences: Boolean = false,
    val restoringPreferences: Boolean = false,
    val canVerifyCleanup: Boolean = false,
    val showCleanupNotice: Boolean = false,
    val monitoringNotice: UiText? = null,
)

internal data class SignalPathState(
    val name: UiText,
    @DrawableRes val deviceIcon: Int,
    val bluetooth: Boolean,
    val unknown: Boolean,
)
