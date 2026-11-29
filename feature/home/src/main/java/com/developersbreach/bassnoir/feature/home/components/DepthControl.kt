package com.developersbreach.bassnoir.feature.home.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import com.developersbreach.bassnoir.feature.home.R
import com.developersbreach.bassnoir.core.ui.requestedDepthText
import com.developersbreach.bassnoir.core.designsystem.DepthValueStyle
import com.developersbreach.bassnoir.core.designsystem.NoirColors
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DepthControl(
    depth: Int,
    fixed: Boolean,
    active: Boolean,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.depth)
    val value = if (fixed) stringResource(R.string.depth_fixed) else requestedDepthText(depth)
    val description = if (fixed) stringResource(R.string.depth_not_adjustable)
        else stringResource(R.string.depth_requested_percent, depth)
    val haptics = LocalHapticFeedback.current
    var focused by remember { mutableStateOf(false) }
    Column(modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                buildAnnotatedString {
                    append(value)
                    val unitIndex = value.indexOf('%')
                    if (unitIndex >= 0) {
                        addStyle(SpanStyle(fontSize = 16.sp, color = NoirColors.Muted), unitIndex, unitIndex + 1)
                    }
                },
                style = DepthValueStyle,
                color = if (active) NoirColors.DepthValue else NoirColors.Muted,
            )
        }
        if (fixed) {
            DepthTrack(null, false)
            Text(description, color = NoirColors.Muted, style = MaterialTheme.typography.bodySmall)
        } else {
            Slider(
                value = depth.toFloat(),
                onValueChange = {
                    val next = it.roundToInt()
                    if (next != depth && (next == 0 || next == 100)) {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    }
                    onChange(next)
                },
                valueRange = 0f..100f,
                steps = 99,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .onFocusChanged { focused = it.isFocused }
                    .then(if (focused) Modifier.border(1.dp, NoirColors.Violet, MaterialTheme.shapes.small) else Modifier)
                    .semantics { contentDescription = label; stateDescription = description },
                thumb = { Spacer(Modifier.size(8.dp)) },
                track = { DepthTrack(it, active) },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.depth_natural), color = NoirColors.Muted,
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.depth_extra), color = NoirColors.Muted,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DepthTrack(slider: SliderState?, active: Boolean) {
    Spacer(Modifier.fillMaxWidth().height(94.dp).drawWithCache {
        val strings = List(15) { index ->
            val p = index / 14f - .5f
            Path().apply {
                for (sample in 0..160) {
                    val u = sample / 160f
                    val y = 50f + p * (7f + 69f * u.pow(1.35f)) + (2f + u * 4f) * sin(u * 10f + p * 3f)
                    val x = u * size.width
                    if (sample == 0) moveTo(x, y * size.height / 100f) else lineTo(x, y * size.height / 100f)
                }
            }
        }
        val selected = Brush.horizontalGradient(*NoirColors.Ribbon, endX = size.width)
        val backgroundStroke = Stroke(.7.dp.toPx())
        val selectedStroke = Stroke(1.dp.toPx())
        onDrawBehind {
            val marker = slider?.value?.div(100f)?.times(size.width)
            scale(if (layoutDirection == LayoutDirection.Rtl) -1f else 1f, 1f) {
                val remainder = if (active) NoirColors.DepthTrack else NoirColors.Line
                strings.forEach { drawPath(it, remainder, style = backgroundStroke) }
                if (marker != null) {
                    clipRect(right = marker) {
                        strings.forEach { drawPath(it, selected, alpha = if (active) 1f else .55f, style = selectedStroke) }
                    }
                    val color = if (active) NoirColors.DepthValue else NoirColors.Quiet
                    drawLine(color, Offset(marker, size.height * .1f), Offset(marker, size.height * .9f), 1.dp.toPx())
                    drawCircle(color, 2.dp.toPx(), Offset(marker, size.height * .1f))
                }
            }
        }
    })
}
