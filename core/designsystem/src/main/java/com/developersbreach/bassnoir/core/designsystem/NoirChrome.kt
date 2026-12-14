package com.developersbreach.bassnoir.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

object NoirIcons {

    val Settings = R.drawable.noir_settings
    val Info = R.drawable.noir_info
    val Next = R.drawable.noir_next
    val Bell = R.drawable.noir_bell
    val Tile = R.drawable.noir_settings_tile
    val Shield = R.drawable.noir_shield
    val Power = R.drawable.noir_power
    val Alert = R.drawable.noir_alert
    val Phone = R.drawable.noir_phone
    val Speaker = R.drawable.noir_speaker
    val Headphones = R.drawable.noir_headphones
    val Buds = R.drawable.noir_buds
    val Usb = R.drawable.noir_usb
    val Wave = R.drawable.noir_wave
    val Bluetooth = R.drawable.noir_bluetooth
}

@Composable
fun NoirIcon(
    @DrawableRes icon: Int,
    modifier: Modifier,
    tint: Color,
) {
    Icon(painterResource(icon), contentDescription = null, modifier = modifier, tint = tint)
}

@Composable
fun NoirBackButton(
    label: String,
    onClick: () -> Unit,
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    NoirIconButton(label = label, onClick = onClick) {
        Canvas(Modifier.size(22.dp)) {
            val start = if (isRtl) size.width * .91f else size.width * .09f
            val end = size.width - start
            val elbow = size.width * if (isRtl) .54f else .46f
            val tip = Offset(start, center.y)
            drawLine(NoirColors.Violet, tip, Offset(end, center.y), 1.5.dp.toPx(), cap = StrokeCap.Round)
            drawLine(NoirColors.Violet, tip, Offset(elbow, size.height * .22f), 1.5.dp.toPx(), cap = StrokeCap.Round)
            drawLine(NoirColors.Violet, tip, Offset(elbow, size.height * .78f), 1.5.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}

@Composable
fun NoirToolbar(
    title: String,
    backLabel: String,
    onBack: () -> Unit,
    actions: @Composable () -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = NoirSpacing.Compact),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NoirBackButton(label = backLabel, onClick = onBack)
        NoirText(
            text = title,
            role = NoirTextRole.ScreenTitle,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        actions()
    }
}

@Composable
fun NoirDivider() {
    HorizontalDivider(color = NoirColors.Line)
}
