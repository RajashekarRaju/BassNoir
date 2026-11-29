package com.developersbreach.bassnoir.production.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.developersbreach.bassnoir.R
import com.developersbreach.bassnoir.production.domain.ExpectedRoute
import com.developersbreach.bassnoir.production.ui.theme.NoirColors

@Composable
internal fun ExpectedRoute.displayName(): String = when (this) {
    ExpectedRoute.Unknown -> stringResource(R.string.route_unknown)
    ExpectedRoute.Multiple -> stringResource(R.string.route_multiple)
    is ExpectedRoute.Output -> name?.takeIf(String::isNotBlank) ?: stringResource(
        when (kind) {
            ExpectedRoute.Kind.Phone -> R.string.route_phone
            ExpectedRoute.Kind.Speaker -> R.string.route_speaker
            ExpectedRoute.Kind.Headphones -> if (bluetooth) R.string.route_headphones else R.string.route_wired
            ExpectedRoute.Kind.Earbuds -> R.string.route_earbuds
            ExpectedRoute.Kind.Usb -> R.string.route_usb
            ExpectedRoute.Kind.Other -> if (bluetooth) R.string.route_bluetooth else R.string.route_other
        }
    )
}

@Composable
internal fun SignalPath(route: ExpectedRoute, compact: Boolean, modifier: Modifier = Modifier) {
    val name = route.displayName()
    val bluetooth = route is ExpectedRoute.Output && route.bluetooth
    val summary = stringResource(
        if (bluetooth) R.string.route_expected_bluetooth else R.string.route_expected, name,
    )
    val deviceIcon = when ((route as? ExpectedRoute.Output)?.kind) {
        ExpectedRoute.Kind.Phone -> R.drawable.noir_phone
        ExpectedRoute.Kind.Speaker -> R.drawable.noir_speaker
        ExpectedRoute.Kind.Headphones -> R.drawable.noir_headphones
        ExpectedRoute.Kind.Earbuds -> R.drawable.noir_buds
        ExpectedRoute.Kind.Usb -> R.drawable.noir_usb
        ExpectedRoute.Kind.Other, null -> R.drawable.noir_wave
    }
    Row(
        modifier.heightIn(min = 58.dp).clearAndSetSemantics { contentDescription = summary },
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.size(if (compact) 54.dp else 72.dp, 48.dp).drawWithCache {
            val strings = List(9) { index ->
                val y = (4f + index * 5f) * size.height / 48f
                val end = (23f + index * .22f) * size.height / 48f
                Path().apply {
                    moveTo(0f, y)
                    cubicTo(size.width * .3f, y, size.width * .32f, end, size.width * .6f, end)
                    lineTo(size.width, end)
                }
            }
            val ink = if (route == ExpectedRoute.Unknown) NoirColors.MutedRibbon else NoirColors.Ribbon
            val brush = Brush.horizontalGradient(*ink, endX = size.width)
            val stroke = Stroke(.85.dp.toPx())
            onDrawBehind {
                scale(if (layoutDirection == LayoutDirection.Rtl) -1f else 1f, 1f) {
                    strings.forEach { drawPath(it, brush, style = stroke) }
                }
            }
        })
        Icon(
            painterResource(deviceIcon), contentDescription = null, modifier = Modifier.size(30.dp),
            tint = if (route == ExpectedRoute.Unknown) NoirColors.Quiet else NoirColors.Violet,
        )
        Text(
            name, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
            color = if (route == ExpectedRoute.Unknown) NoirColors.Quiet else NoirColors.RouteText,
        )
        if (bluetooth) {
            Icon(painterResource(R.drawable.noir_bluetooth), contentDescription = null,
                modifier = Modifier.size(16.dp, 22.dp), tint = NoirColors.Violet)
        }
    }
}
