package com.developersbreach.bassnoir.core.designsystem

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Scrollable support layout; the footer follows content at large text sizes. */
@Composable
fun NoirSupportScreen(
    title: String,
    backLabel: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    NoirScreenSurface(dormant = true, motion = false) {
        Column(
            Modifier
                .widthIn(max = NoirSpacing.ContentWidth)
                .fillMaxSize(),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = NoirSpacing.Compact, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NoirBackButton(label = backLabel, onClick = onBack)
                NoirText(text = title, role = NoirTextRole.ScreenTitle)
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(
                        rememberScrollState(),
                    ).padding(horizontal = NoirSpacing.Content, vertical = NoirSpacing.Section),
                verticalArrangement = Arrangement.spacedBy(NoirSpacing.Section),
                content = content,
            )
        }
    }
}

@Composable
fun NoirSettingRow(
    title: String,
    description: String,
    onClick: () -> Unit,
    icon: Int? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = NoirSpacing.Target)
            .padding(vertical = 12.dp),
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
        Column(Modifier.weight(1f)) {
            NoirText(text = title, role = NoirTextRole.Body)
            NoirText(text = description, role = NoirTextRole.Detail, color = NoirColors.Muted)
        }
    }
    NoirDivider()
}

@Composable
fun NoirSettingSwitch(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean = true,
    icon: Int? = null,
    onChange: (Boolean) -> Unit,
) {
    Row(Modifier.fillMaxWidth().heightIn(min = NoirSpacing.Target), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            NoirIcon(
                icon = icon,
                modifier = Modifier
                    .padding(end = 14.dp)
                    .size(22.dp),
                tint = NoirColors.Violet,
            )
        }
        Column(
            Modifier
                .weight(1f)
                .padding(end = 12.dp),
        ) {
            NoirText(text = title, role = NoirTextRole.Body)
            NoirText(text = description, role = NoirTextRole.Detail, color = NoirColors.Muted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            enabled = enabled,
            modifier = Modifier.semanticsLabel(title),
        )
    }
    NoirDivider()
}

private fun Modifier.semanticsLabel(
    label: String,
): Modifier {
    return this.then(Modifier.semantics { contentDescription = label })
}

/** Static shared support illustration; no runtime audio evidence or animation. */
@Composable
fun NoirSupportRibbon(
    expanded: Boolean = false,
    modifier: Modifier = Modifier,
    dormant: Boolean = false,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(if (expanded) 260.dp else 108.dp)
            .clipToBounds()
            .drawWithCache {
                val brush = Brush.horizontalGradient(
                    *(if (dormant) NoirColors.MutedRibbon else NoirColors.Ribbon),
                    endX = size.width,
                )
                // Match the supplied SVG's xMidYMid slice transform, including small-art cropping.
                val scale = max(size.width / 390f, size.height / 352f)
                val offsetX = (size.width - 390f * scale) / 2f
                val offsetY = (size.height - 352f * scale) / 2f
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
                        val x = u * 390f * scale + offsetX
                        val scaled = y * scale + offsetY
                        if (sample == 0) {
                            path.moveTo(x, scaled)
                        } else {
                            path.lineTo(x, scaled)
                        }
                    }
                    path
                }
                val stroke = Stroke((.65f + .23f * energy) * scale)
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
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            NoirText(text = title, role = NoirTextRole.Body)
            NoirText(text = description, role = NoirTextRole.Detail, color = NoirColors.Muted)
        }
    }
}
