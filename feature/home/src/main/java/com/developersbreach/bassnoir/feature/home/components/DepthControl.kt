package com.developersbreach.bassnoir.feature.home.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.developersbreach.bassnoir.core.designsystem.NoirColors
import com.developersbreach.bassnoir.core.designsystem.NoirDepthValue
import com.developersbreach.bassnoir.core.designsystem.NoirPercentSlider
import com.developersbreach.bassnoir.core.designsystem.NoirText
import com.developersbreach.bassnoir.core.designsystem.NoirTextRole
import com.developersbreach.bassnoir.core.ui.depthPercentSymbol
import com.developersbreach.bassnoir.core.ui.depthText
import com.developersbreach.bassnoir.feature.home.R
import kotlin.math.pow
import kotlin.math.sin

@Composable
internal fun DepthControl(
    depth: Int,
    fixed: Boolean,
    active: Boolean,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onFinished: () -> Unit = {},
) {
    val label = stringResource(R.string.depth)
    val value = if (fixed) {
        stringResource(R.string.depth_fixed)
    } else {
        depthText(percent = depth)
    }
    val description = if (fixed) {
        stringResource(R.string.depth_not_adjustable)
    } else {
        stringResource(R.string.depth_requested_percent, value)
    }
    Column(modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NoirText(text = label, role = NoirTextRole.Section, modifier = Modifier.weight(1f))
            NoirDepthValue(value = value, percentSymbol = depthPercentSymbol(), active = active)
        }
        if (fixed) {
            DepthTrack(fraction = null, active = false)
            NoirText(text = description, role = NoirTextRole.Detail, color = NoirColors.Muted)
        } else {
            NoirPercentSlider(
                value = depth,
                label = label,
                description = description,
                onChange = onChange,
                onFinished = onFinished,
            ) { fraction ->
                DepthTrack(fraction = fraction, active = active)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                NoirText(
                    text = stringResource(R.string.depth_natural),
                    role = NoirTextRole.Detail,
                    color = NoirColors.Muted,
                    modifier = Modifier.weight(1f),
                )
                NoirText(
                    text = stringResource(R.string.depth_extra),
                    role = NoirTextRole.Detail,
                    color = NoirColors.Muted,
                )
            }
        }
    }
}

@Composable
private fun DepthTrack(
    fraction: (() -> Float)?,
    active: Boolean,
) {
    Spacer(
        Modifier
            .fillMaxWidth()
            .height(94.dp)
            .drawWithCache {
                val strings = List(15) { index ->
                    val p = index / 14f - .5f
                    Path().apply {
                        for (sample in 0..160) {
                            val u = sample / 160f
                            val y = 50f + p * (
                                7f + 69f * u.pow(1.35f)
                            ) + (2f + u * 4f) * sin(u * 10f + p * 3f)
                            val x = u * size.width
                            if (sample == 0) {
                                moveTo(x, y * size.height / 100f)
                            } else {
                                lineTo(x, y * size.height / 100f)
                            }
                        }
                    }
                }
                val selected = Brush.horizontalGradient(*NoirColors.Ribbon, endX = size.width)
                val backgroundStroke = Stroke(.7.dp.toPx())
                val selectedStroke = Stroke(1.dp.toPx())
                onDrawBehind {
                    val marker = fraction?.invoke()?.times(size.width)
                    scale(if (layoutDirection == LayoutDirection.Rtl) -1f else 1f, 1f) {
                        val remainder = if (active) NoirColors.DepthTrack else NoirColors.Line
                        strings.forEach {
                            drawPath(it, remainder, style = backgroundStroke)
                        }
                        if (marker != null) {
                            clipRect(right = marker) {
                                strings.forEach {
                                    drawPath(it, selected, alpha = if (active) 1f else .55f, style = selectedStroke)
                                }
                            }
                            val color = if (active) NoirColors.DepthValue else NoirColors.Quiet
                            drawLine(
                                color,
                                Offset(marker, size.height * .1f),
                                Offset(marker, size.height * .9f),
                                1.dp.toPx(),
                            )
                            drawCircle(color, 2.dp.toPx(), Offset(marker, size.height * .1f))
                        }
                    }
                }
            },
    )
}
