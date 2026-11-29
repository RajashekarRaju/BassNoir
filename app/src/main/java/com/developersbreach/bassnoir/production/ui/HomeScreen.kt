package com.developersbreach.bassnoir.production.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.developersbreach.bassnoir.R
import com.developersbreach.bassnoir.production.domain.DepthCapability
import com.developersbreach.bassnoir.production.domain.PlaybackIntent
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.PlaybackState
import com.developersbreach.bassnoir.production.domain.PlaybackStatus
import com.developersbreach.bassnoir.production.ui.components.DepthControl
import com.developersbreach.bassnoir.production.ui.components.LivingStrings
import com.developersbreach.bassnoir.production.ui.components.SignalPath
import com.developersbreach.bassnoir.production.ui.theme.NoirColors
import com.developersbreach.bassnoir.production.ui.theme.NoirSpacing

@Composable
internal fun HomeScreen(
    state: PlaybackState,
    dispatch: (PlaybackIntent) -> Unit,
    motion: Boolean,
    openStatus: () -> Unit,
) {
    val status = state.status
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth < 360.dp
        val side = if (compact) NoirSpacing.Compact else NoirSpacing.Content
        val tallSpace = (maxHeight - 790.dp).coerceIn(0.dp, 110.dp)
        val heroHeight = (maxHeight - 414.dp).coerceIn(196.dp, 352.dp) + tallSpace * .20f
        val routeGap = if (maxHeight < 680.dp) NoirSpacing.Section else 43.dp + tallSpace * .25f
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = NoirSpacing.Section),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HomeHeader(openStatus, Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = side))
            HomeHero(
                status = status,
                requested = state.request == PlaybackRequest.Awakened,
                depth = state.requestedDepth,
                motion = motion,
                artworkHeight = heroHeight,
                side = side,
                onToggle = { dispatch(PlaybackIntent.Toggle) },
            )
            Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = side)) {
                DepthControl(
                    state.requestedDepth, state.processing.depthCapability == DepthCapability.Fixed, status == PlaybackStatus.Awakened,
                    onChange = { dispatch(PlaybackIntent.SetDepth(it)) },
                    modifier = Modifier.padding(top = NoirSpacing.Section + tallSpace * .10f),
                )
                SignalPath(state.expectedRoute, compact, Modifier.fillMaxWidth().padding(top = routeGap))
            }
        }
    }
}

@Composable
private fun HomeHero(
    status: PlaybackStatus,
    requested: Boolean,
    depth: Int,
    motion: Boolean,
    artworkHeight: Dp,
    side: Dp,
    onToggle: () -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val haptics = LocalHapticFeedback.current
    val request = stringResource(if (requested) R.string.request_awakened else R.string.request_dormant)
    val type = MaterialTheme.typography.headlineMedium
    val labelSpace = with(LocalDensity.current) { type.lineHeight.toDp() }
    val extraHeight = (labelSpace - 34.dp).coerceAtLeast(0.dp)

    Box(
        Modifier.fillMaxWidth().height(artworkHeight + extraHeight).clipToBounds()
            .toggleable(
                value = requested, role = Role.Switch, interactionSource = interactions, indication = null,
                onValueChange = {
                    haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                    onToggle()
                },
            )
            .semantics {
                stateDescription = request
                liveRegion = LiveRegionMode.Polite
            },
    ) {
        LivingStrings(status, depth, motion, Modifier.fillMaxWidth().height(artworkHeight))
        Text(
            text = stringResource(status.labelResource()),
            style = type,
            color = when (status) {
                PlaybackStatus.Dormant, PlaybackStatus.Releasing -> NoirColors.Muted
                PlaybackStatus.Unavailable, PlaybackStatus.Interrupted -> NoirColors.Warning
                else -> NoirColors.Text
            },
            textAlign = TextAlign.Center,
            textDecoration = if (focused) TextDecoration.Underline else null,
            modifier = Modifier.align(Alignment.BottomCenter).padding(start = side, end = side, bottom = 56.dp),
        )
    }
}

@Composable
private fun HomeHeader(openStatus: () -> Unit, modifier: Modifier = Modifier) {
    var menuOpen by remember { mutableStateOf(false) }
    val bass = stringResource(R.string.wordmark_bass)
    val noir = stringResource(R.string.wordmark_noir)
    val menuLabel = stringResource(R.string.home_open_menu)
    Row(
        modifier.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            buildAnnotatedString {
                append(bass)
                append(" ")
                withStyle(SpanStyle(color = NoirColors.Violet)) { append(noir) }
            },
            style = MaterialTheme.typography.displayLarge,
            modifier = Modifier.weight(1f),
        )
        Box {
            IconButton(
                onClick = { menuOpen = true },
                modifier = Modifier.size(NoirSpacing.Target).semantics { contentDescription = menuLabel },
            ) {
                Canvas(Modifier.fillMaxSize(.5f)) {
                    for (index in -1..1) {
                        drawCircle(NoirColors.Muted, 1.5.dp.toPx(),
                            Offset(center.x, center.y + index * 5.dp.toPx()))
                    }
                }
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                shape = MaterialTheme.shapes.medium,
                containerColor = NoirColors.Surface,
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.service_status)) },
                    onClick = { menuOpen = false; openStatus() },
                )
            }
        }
    }
}

internal fun PlaybackStatus.labelResource(): Int = when (this) {
    PlaybackStatus.Dormant -> R.string.status_dormant
    PlaybackStatus.Awakening -> R.string.status_awakening
    PlaybackStatus.Awakened -> R.string.status_awakened
    PlaybackStatus.Waiting -> R.string.status_waiting
    PlaybackStatus.Unavailable -> R.string.status_unavailable
    PlaybackStatus.Releasing -> R.string.status_releasing
    PlaybackStatus.Interrupted -> R.string.status_interrupted
}
