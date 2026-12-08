package com.developersbreach.bassnoir.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

object NoirIcons {

    val Bell = R.drawable.noir_bell
    val Tile = R.drawable.noir_tile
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
            val start = if (isRtl) size.width * .8f else size.width * .2f
            val end = size.width - start
            val elbow = size.width * .5f
            val tip = Offset(start, center.y)
            drawLine(NoirColors.Muted, tip, Offset(end, center.y), 1.5.dp.toPx())
            drawLine(NoirColors.Muted, tip, Offset(elbow, size.height * .2f), 1.5.dp.toPx())
            drawLine(NoirColors.Muted, tip, Offset(elbow, size.height * .8f), 1.5.dp.toPx())
        }
    }
}

@Composable
fun NoirOverflowButton(
    label: String,
    onClick: () -> Unit,
) {
    NoirIconButton(label = label, onClick = onClick) {
        Canvas(Modifier.fillMaxSize(.5f)) {
            for (index in -1..1) {
                drawCircle(NoirColors.Muted, 1.5.dp.toPx(), Offset(center.x, center.y + index * 5.dp.toPx()))
            }
        }
    }
}

@Composable
fun NoirMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        shape = MaterialTheme.shapes.medium,
        containerColor = NoirColors.Surface,
    ) { content() }
}

@Composable
fun NoirMenuItem(
    label: String,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Text(label)
        },
        onClick = onClick,
    )
}

@Composable
fun NoirDivider() {
    HorizontalDivider(color = NoirColors.Line)
}
