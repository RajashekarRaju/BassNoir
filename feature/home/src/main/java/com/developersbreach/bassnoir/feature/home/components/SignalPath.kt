package com.developersbreach.bassnoir.feature.home.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.developersbreach.bassnoir.core.designsystem.NoirColors
import com.developersbreach.bassnoir.core.designsystem.NoirIcon
import com.developersbreach.bassnoir.core.designsystem.NoirIcons
import com.developersbreach.bassnoir.core.designsystem.NoirText
import com.developersbreach.bassnoir.core.designsystem.NoirTextRole
import com.developersbreach.bassnoir.core.ui.resolve
import com.developersbreach.bassnoir.feature.home.R
import com.developersbreach.bassnoir.feature.home.SignalPathState

@Composable
internal fun SignalPath(
    route: SignalPathState,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val name = route.name.resolve()
    val summary = stringResource(
        if (route.bluetooth) R.string.route_expected_bluetooth else R.string.route_expected,
        name,
    )
    Row(
        modifier
            .heightIn(min = 58.dp)
            .clearAndSetSemantics { contentDescription = summary },
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(
            Modifier
                .size(if (compact) 54.dp else 72.dp, 48.dp)
                .drawWithCache {
                    val strings = List(9) { index ->
                        val y = (4f + index * 5f) * size.height / 48f
                        val end = (23f + index * .22f) * size.height / 48f
                        Path().apply {
                            moveTo(0f, y)
                            cubicTo(size.width * .3f, y, size.width * .32f, end, size.width * .6f, end)
                            lineTo(size.width, end)
                        }
                    }
                    val ink = if (route.unknown) NoirColors.MutedRibbon else NoirColors.Ribbon
                    val brush = Brush.horizontalGradient(*ink, endX = size.width)
                    val stroke = Stroke(.85.dp.toPx())
                    onDrawBehind {
                        scale(if (layoutDirection == LayoutDirection.Rtl) -1f else 1f, 1f) {
                            strings.forEach {
                                drawPath(it, brush, style = stroke)
                            }
                        }
                    }
                },
        )
        NoirIcon(
            icon = route.deviceIcon,
            modifier = Modifier.size(30.dp),
            tint = if (route.unknown) NoirColors.Quiet else NoirColors.Violet,
        )
        NoirText(
            text = name,
            role = NoirTextRole.Route,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = if (route.unknown) NoirColors.Quiet else NoirColors.RouteText,
        )
        if (route.bluetooth) {
            NoirIcon(icon = NoirIcons.Bluetooth, modifier = Modifier.size(16.dp, 22.dp), tint = NoirColors.Violet)
        }
    }
}
