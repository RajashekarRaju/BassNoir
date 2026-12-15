package com.developersbreach.bassnoir.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Scrollable support layout; the footer follows content at large text sizes. */
@Composable
fun NoirSupportScreen(
    title: String,
    backLabel: String,
    onBack: () -> Unit,
    contentSpacing: Dp = NoirSpacing.Section,
    content: @Composable ColumnScope.() -> Unit,
) {
    NoirScreenSurface(dormant = true, motion = false) {
        Column(
            Modifier
                .widthIn(max = NoirSpacing.ContentWidth)
                .fillMaxSize(),
        ) {
            NoirToolbar(title = title, backLabel = backLabel, onBack = onBack)
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(
                        rememberScrollState(),
                    ).padding(horizontal = NoirSpacing.Content, vertical = NoirSpacing.Section),
                verticalArrangement = Arrangement.spacedBy(contentSpacing),
                content = content,
            )
        }
    }
}

@Composable
fun NoirSectionHeading(
    title: String,
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(NoirSpacing.ControlPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NoirText(
            text = title,
            role = NoirTextRole.Label,
            color = NoirColors.Violet,
            modifier = Modifier.widthIn(max = NoirSpacing.SectionHeadingMaxWidth).semantics { heading() },
        )
        Box(Modifier.weight(1f)) {
            NoirDivider()
        }
    }
}

@Composable
fun NoirSettingRow(
    title: String,
    description: String,
    onClick: () -> Unit,
    icon: Int? = null,
    enabled: Boolean = true,
    showDivider: Boolean = false,
) {
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .heightIn(min = NoirSpacing.Target)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                NoirIcon(
                    icon = icon,
                    modifier = Modifier
                        .padding(end = 14.dp)
                        .size(22.dp),
                    tint = NoirColors.Violet,
                )
            }
            NoirRowText(
                title = title,
                description = description,
                titleRole = NoirTextRole.Label,
                modifier = Modifier.weight(1f).padding(end = NoirSpacing.ControlPadding),
            )
            NoirIcon(icon = NoirIcons.Next, modifier = Modifier.size(NoirSpacing.Icon), tint = NoirColors.Violet)
        }
        if (showDivider) {
            NoirDivider()
        }
    }
}

@Composable
fun NoirSettingSwitch(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean = true,
    icon: Int? = null,
    showDivider: Boolean = false,
    onChange: (Boolean) -> Unit,
) {
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = NoirSpacing.Target)
                .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
                .semantics { contentDescription = title }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                NoirIcon(
                    icon = icon,
                    modifier = Modifier
                        .padding(end = 14.dp)
                        .size(22.dp),
                    tint = NoirColors.Violet,
                )
            }
            NoirRowText(
                title = title,
                description = description,
                titleRole = NoirTextRole.Body,
                modifier = Modifier.weight(1f).padding(end = NoirSpacing.ControlPadding),
            )
            NoirSwitchTrack(checked = checked, enabled = enabled)
        }
        if (showDivider) {
            NoirDivider()
        }
    }
}

@Composable
private fun NoirSwitchTrack(
    checked: Boolean,
    enabled: Boolean,
) {
    val active = enabled && checked
    val track = when {
        active -> NoirColors.SwitchTrackOn
        enabled -> NoirColors.Surface
        else -> NoirColors.Surface.copy(alpha = .75f)
    }
    val thumb = when {
        active -> Brush.verticalGradient(listOf(NoirColors.DepthValue, NoirColors.Violet))
        enabled -> SolidColor(NoirColors.SwitchOffThumb)
        else -> SolidColor(NoirColors.SwitchDisabledThumb)
    }
    val outline = if (active) {
        Modifier.border(NoirSpacing.Stroke, NoirColors.Violet.copy(alpha = .30f), CircleShape)
    } else {
        Modifier
    }
    Box(
        Modifier
            .size(width = NoirSpacing.SwitchTrackWidth, height = NoirSpacing.SwitchTrackHeight)
            .clip(CircleShape)
            .background(track)
            .then(outline)
            .drawWithCache {
                val rtl = layoutDirection == LayoutDirection.Rtl
                val leading = if (rtl) size.width else 0f
                val span = if (rtl) -size.width else size.width
                val bend = if (checked) .49f else .65f
                val opacity = if (enabled) .31f else .22f
                val brush = Brush.horizontalGradient(
                    0f to if (active) NoirColors.Violet else NoirColors.Quiet.copy(alpha = opacity * .40f),
                    .48f to if (active) NoirColors.Violet else NoirColors.Quiet.copy(alpha = opacity),
                    .74f to if (active) NoirColors.Amber else NoirColors.Quiet.copy(alpha = opacity),
                    1f to if (active) NoirColors.Amber else NoirColors.Quiet.copy(alpha = opacity * .52f),
                    startX = leading,
                    endX = leading + span,
                )
                val paths = List(3) { index ->
                    val shift = index * size.height * .087f
                    val low = size.height * .90f + shift
                    val high = size.height * .18f + shift
                    Path().apply {
                        moveTo(leading, low)
                        cubicTo(
                            leading + span * bend,
                            low + size.height * .06f,
                            leading + span * (bend - .19f),
                            high - size.height * .12f,
                            leading + span * (bend + .31f),
                            high,
                        )
                        cubicTo(
                            leading + span * (bend + .34f),
                            high,
                            leading + span * .98f,
                            high + size.height * .06f,
                            leading + span,
                            high + size.height * .09f,
                        )
                    }
                }
                val stroke = Stroke(NoirSpacing.SwitchStringStroke.toPx())
                onDrawBehind { paths.forEach { path -> drawPath(path, brush, style = stroke) } }
            }.padding(NoirSpacing.SwitchThumbInset),
    ) {
        Box(
            Modifier
                .align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
                .size(NoirSpacing.SwitchThumbSize)
                .background(thumb, CircleShape),
        )
    }
}

/** Static shared support illustration; no runtime audio evidence or animation. */
@Composable
fun NoirSupportRibbon(
    modifier: Modifier = Modifier,
    expanded: Boolean = false,
    dormant: Boolean = false,
    wide: Boolean = false,
    fitVertically: Boolean = false,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(
                when {
                    expanded -> 260.dp
                    dormant -> 56.dp
                    else -> 108.dp
                },
            ).clipToBounds()
            .drawWithCache {
                val brush = Brush.horizontalGradient(
                    *(if (dormant) NoirColors.MutedRibbon else NoirColors.Ribbon),
                    endX = size.width,
                )
                // Keep the static support ribbon centered within its available height.
                // A conservative analytic envelope includes every sinusoid, strand spread and half stroke.
                // Only onboarding opts in; other support consumers and Home retain their geometry.
                val envelope = 245f
                val referenceHeight = if (fitVertically) {
                    envelope
                } else if (dormant) {
                    118f
                } else {
                    290f
                }
                val scaleY = min(size.width / 390f, size.height / referenceHeight)
                val scaleX = if (wide || dormant) size.width / 390f else scaleY
                val offsetX = (size.width - 390f * scaleX) / 2f
                val offsetY = size.height / 2f - 151f * scaleY
                val energy = if (dormant) 0f else 1f
                val paths = List(42) { index ->
                    val p = index / 41f
                    val path = Path()
                    for (sample in 0..196) {
                        val u = sample / 196f
                        val y = 151f + (p - .5f) * (21f + energy * 85f) + energy * .975f *
                            (
                                40f * sin(u * 8.5f - 1.4f + p * 1.7f) + 18f * cos(u * 13f + .91f + p * 3f) +
                                    11f * sin(u * 5f + .77f + p * 4f)
                            ) +
                            1.7f * sin(u * 7f + p)
                        val x = u * 390f * scaleX + offsetX
                        val scaled = y * scaleY + offsetY
                        if (sample == 0) {
                            path.moveTo(x, scaled)
                        } else {
                            path.lineTo(x, scaled)
                        }
                    }
                    path
                }
                val stroke = Stroke((.65f + .23f * energy) * scaleY)
                onDrawBehind {
                    paths.forEachIndexed { index, path ->
                        drawPath(
                            path,
                            brush,
                            alpha = (.4f + index / 41f * .52f) * (.55f + energy * .45f),
                            style = stroke,
                        )
                    }
                }
            },
    )
}

@Composable
fun NoirInformationRow(
    icon: Int,
    title: String,
    description: String,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        NoirIcon(icon = icon, modifier = Modifier.size(24.dp), tint = NoirColors.Violet)
        NoirRowText(
            title = title,
            description = description,
            titleRole = NoirTextRole.Body,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun NoirRowText(
    title: String,
    description: String,
    titleRole: NoirTextRole,
    modifier: Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(NoirSpacing.RowTextGap)) {
        NoirText(text = title, role = titleRole)

        if (description.isNotBlank()) {
            NoirText(text = description, role = NoirTextRole.Detail, color = NoirColors.Muted)
        }
    }
}
