package com.developersbreach.bassnoir.core.designsystem

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

fun HapticFeedback.noirRequestChanged(
    enabled: Boolean,
) {
    performHapticFeedback(if (enabled) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoirPercentSlider(
    value: Int,
    label: String,
    description: String,
    onChange: (Int) -> Unit,
    onFinished: () -> Unit = {},
    track: @Composable (fraction: () -> Float) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var focused by remember {
        mutableStateOf(false)
    }
    Slider(
        value = value.toFloat(),
        onValueChange = {
            val next = it.roundToInt()
            if (next != value && (next == 0 || next == 100)) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            }
            onChange(next)
        },
        onValueChangeFinished = onFinished,
        valueRange = 0f..100f,
        steps = 99,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .onFocusChanged { focused = it.isFocused }
            .then(
                if (focused) {
                    Modifier.border(1.dp, NoirColors.Violet, MaterialTheme.shapes.small)
                } else {
                    Modifier
                },
            ).semantics {
                contentDescription = label
                stateDescription = description
            },
        thumb = {
            Spacer(Modifier.size(8.dp))
        },
        track = { slider -> track { slider.value / 100f } },
    )
}
