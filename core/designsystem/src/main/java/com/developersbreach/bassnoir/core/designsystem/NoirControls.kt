package com.developersbreach.bassnoir.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Composable
fun NoirIconButton(
    label: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    IconButton(
        onClick,
        Modifier
            .size(NoirSpacing.Target)
            .semantics { contentDescription = label },
    ) {
        icon()
    }
}

@Composable
fun NoirPrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val focused = interactionSource.collectIsFocusedAsState().value
    val pressed = interactionSource.collectIsPressedAsState().value
    val color = when {
        !enabled && !loading -> NoirColors.DisabledAction
        pressed && enabled && !loading -> NoirColors.Line
        else -> NoirColors.Surface
    }
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = NoirSpacing.Target).semantics { role = Role.Button },
        enabled = enabled && !loading,
        shape = MaterialTheme.shapes.large,
        color = color,
        border = if (focused && enabled && !loading) BorderStroke(NoirSpacing.Stroke, NoirColors.Violet) else null,
        interactionSource = interactionSource,
    ) {
        Box(
            contentAlignment = Alignment.Center,
        ) {
            if (enabled || loading) {
                NoirButtonStrings(modifier = Modifier.matchParentSize(), subdued = loading)
            }
            val labelStartInset = if (loading) {
                NoirSpacing.ActionLabelInset - NoirSpacing.Icon - NoirSpacing.ControlPadding
            } else {
                NoirSpacing.ActionLabelInset
            }
            Row(
                modifier = Modifier.padding(
                    start = labelStartInset,
                    end = NoirSpacing.ActionLabelInset,
                    top = NoirSpacing.ControlPadding,
                    bottom = NoirSpacing.ControlPadding,
                ),
                horizontalArrangement = Arrangement.spacedBy(NoirSpacing.ControlPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NoirText(
                    text = label,
                    role = NoirTextRole.Label,
                    modifier = Modifier.weight(1f, fill = false),
                    color = if (enabled || loading) NoirColors.Text else NoirColors.Muted,
                )
                if (loading) {
                    NoirLoadingIndicator()
                }
            }
        }
    }
}

@Composable
private fun NoirButtonStrings(
    modifier: Modifier,
    subdued: Boolean,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier) {
        val maxWidth = if (subdued) {
            NoirSpacing.ActionLabelInset + NoirSpacing.ControlPadding
        } else {
            NoirSpacing.ActionAccentMaxWidth
        }
        val width = minOf(size.width * .43f, maxWidth.toPx())
        val height = minOf(size.height, NoirSpacing.Target.toPx())
        val trailing = if (rtl) 0f else size.width
        val direction = if (rtl) -1f else 1f
        val start = trailing - width * direction
        val opacity = if (subdued) .29f else 1f
        val brush = Brush.horizontalGradient(
            0f to NoirColors.Violet.copy(alpha = 0f),
            .30f to NoirColors.Violet.copy(alpha = .72f * opacity),
            .58f to NoirColors.Violet.copy(alpha = opacity),
            .86f to NoirColors.Amber.copy(alpha = opacity),
            startX = start,
            endX = trailing,
        )
        for (index in 0..2) {
            val offset = index * height * .07f
            val low = size.height - height * .015f + offset
            val high = size.height - height * .63f + offset
            val path = Path().apply {
                moveTo(start, low)
                cubicTo(
                    start + width * direction * .66f,
                    low,
                    start + width * direction * .49f,
                    high - height * .10f,
                    trailing,
                    high,
                )
            }
            drawPath(path, brush, style = Stroke(NoirSpacing.Stroke.toPx(), cap = StrokeCap.Round))
        }
    }
}

@Composable
fun NoirSecondaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    OutlinedButton(
        onClick,
        modifier.heightIn(min = NoirSpacing.Target),
        enabled = enabled,
        border = BorderStroke(NoirSpacing.Stroke, if (enabled) NoirColors.Violet else NoirColors.Line),
        shape = MaterialTheme.shapes.large,
    ) {
        NoirText(text = label, role = NoirTextRole.Label, color = if (enabled) NoirColors.Text else NoirColors.Quiet)
    }
}

@Composable
fun NoirLoadingIndicator(
    modifier: Modifier = Modifier,
) {
    CircularProgressIndicator(
        modifier = modifier.size(NoirSpacing.Icon),
        color = NoirColors.Violet,
        strokeWidth = 2.dp,
        trackColor = NoirColors.Line,
    )
}

@Composable
fun NoirNotice(
    message: String,
    warning: Boolean,
    modifier: Modifier = Modifier,
) {
    val color = if (warning) NoirColors.Warning else NoirColors.Muted
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = if (warning) NoirColors.Warning.copy(alpha = .06f) else NoirColors.Surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(NoirSpacing.Stroke, if (warning) color else NoirColors.Line),
    ) {
        Row(
            Modifier.padding(NoirSpacing.ControlPadding),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(NoirSpacing.ControlPadding),
        ) {
            NoirIcon(
                icon = if (warning) NoirIcons.Alert else NoirIcons.Info,
                modifier = Modifier.size(NoirSpacing.Icon),
                tint = color,
            )
            NoirText(text = message, role = NoirTextRole.Body, color = color)
        }
    }
}
