package com.developersbreach.bassnoir.core.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

sealed interface UiText {
    data class Resource(@StringRes val id: Int) : UiText

    /** Text supplied by an external device or platform, never authored app copy. */
    data class External(val value: String) : UiText
}

@Composable
fun UiText.resolve() = when (this) {
    is UiText.Resource -> stringResource(id)
    is UiText.External -> value
}

@Composable
fun requestedDepthText(percent: Int) = stringResource(R.string.depth_percent, percent)
