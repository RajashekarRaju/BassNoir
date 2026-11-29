package com.developersbreach.bassnoir.core.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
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
fun depthText(percent: Int): String {
    val locale = LocalConfiguration.current.locales[0]
    val format = remember(locale) { NumberFormat.getPercentInstance(locale) }
    return format.format(percent / 100.0)
}

@Composable
fun depthPercentSymbol(): Char {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { DecimalFormatSymbols.getInstance(locale).percent }
}
