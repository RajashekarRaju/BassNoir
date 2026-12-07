package com.developersbreach.bassnoir.feature.servicestatus

import com.developersbreach.bassnoir.core.ui.UiText

internal data class ServiceStatusState(
    val status: UiText,
    val request: UiText,
    val requestedDepth: Int,
    val attachmentAvailability: UiText?,
    val failure: UiText?,
    val preferenceFailure: UiText?,
    val showAppliedDepth: Boolean,
    val appliedDepth: Int?,
    val route: UiText,
    val attachment: UiText,
    val control: UiText,
    val nativeEnabled: UiText,
    val recovery: UiText,
    val canDisable: Boolean,
)
