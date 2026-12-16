package com.developersbreach.bassnoir.feature.home.screen

import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.developersbreach.bassnoir.core.designsystem.NoirColors
import com.developersbreach.bassnoir.core.designsystem.NoirIcon
import com.developersbreach.bassnoir.core.designsystem.NoirIconButton
import com.developersbreach.bassnoir.core.designsystem.NoirIcons
import com.developersbreach.bassnoir.core.designsystem.NoirNotice
import com.developersbreach.bassnoir.core.designsystem.NoirPrimaryButton
import com.developersbreach.bassnoir.core.designsystem.NoirScreenSurface
import com.developersbreach.bassnoir.core.designsystem.NoirSecondaryButton
import com.developersbreach.bassnoir.core.designsystem.NoirSpacing
import com.developersbreach.bassnoir.core.designsystem.NoirText
import com.developersbreach.bassnoir.core.designsystem.NoirTextRole
import com.developersbreach.bassnoir.core.designsystem.NoirWordmark
import com.developersbreach.bassnoir.core.designsystem.noirRequestChanged
import com.developersbreach.bassnoir.core.ui.UiText
import com.developersbreach.bassnoir.core.ui.resolve
import com.developersbreach.bassnoir.feature.home.HeroVisual
import com.developersbreach.bassnoir.feature.home.HomeEvent
import com.developersbreach.bassnoir.feature.home.HomeState
import com.developersbreach.bassnoir.feature.home.R
import com.developersbreach.bassnoir.feature.home.components.DepthControl
import com.developersbreach.bassnoir.feature.home.components.SignalPath
import com.developersbreach.bassnoir.feature.home.rendering.LivingStrings

@Composable
internal fun HomeScreen(
    state: HomeState,
    motion: Boolean,
    showSettings: Boolean = true,
    onEvent: (HomeEvent) -> Unit,
) {
    val status = state.visual
    NoirScreenSurface(dormant = status == HeroVisual.Dormant || status == HeroVisual.Releasing, motion = motion) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxWidth < 360.dp
            val side = if (compact) NoirSpacing.Compact else NoirSpacing.Content
            val tallSpace = (maxHeight - 790.dp).coerceIn(0.dp, 110.dp)
            val heroHeight = (maxHeight - 414.dp).coerceIn(196.dp, 352.dp) + tallSpace * .20f
            val routeGap = if (maxHeight < 680.dp) NoirSpacing.Section else 43.dp + tallSpace * .25f
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = NoirSpacing.Section),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                HomeHeader(
                    onEvent = onEvent,
                    showSettings = showSettings,
                    modifier = Modifier
                        .widthIn(max = NoirSpacing.ContentWidth)
                        .fillMaxWidth()
                        .padding(horizontal = side),
                )
                HomeHero(
                    status = status,
                    label = state.label,
                    requested = state.requested,
                    verifyCleanup = state.canVerifyCleanup,
                    enabled = state.canToggle,
                    failure = state.failure,
                    depth = state.depth,
                    motion = motion,
                    artworkHeight = heroHeight,
                    side = side,
                    onToggle = {
                        onEvent(HomeEvent.ToggleRequest)
                    },
                )
                Column(
                    Modifier
                        .widthIn(max = NoirSpacing.ContentWidth)
                        .fillMaxWidth()
                        .padding(horizontal = side),
                ) {
                    DepthControl(
                        depth = state.depth,
                        fixed = state.fixedDepth,
                        active = status == HeroVisual.Awakened,
                        onFinished = {
                            onEvent(HomeEvent.FinishDepth)
                        },
                        onChange = {
                            onEvent(HomeEvent.ChangeDepth(percent = it))
                        },
                        modifier = Modifier.padding(top = NoirSpacing.Section + tallSpace * .10f),
                    )
                    state.failure?.let {
                        NoirNotice(message = it.resolve(), warning = true, modifier = Modifier.padding(top = 8.dp))
                    }
                    state.monitoringNotice?.let {
                        NoirNotice(message = it.resolve(), warning = false)
                        NoirSecondaryButton(
                            label = stringResource(R.string.home_monitoring_settings),
                            onClick = {
                                onEvent(HomeEvent.OpenMonitoringSettings)
                            },
                        )
                    }
                    state.preferenceFailure?.let {
                        NoirNotice(message = it.resolve(), warning = true, modifier = Modifier.padding(top = 8.dp))
                    }
                    if (state.restoringPreferences) {
                        NoirNotice(message = stringResource(R.string.home_restoring_preferences), warning = false)
                    }
                    if (state.canRetryPreferences) {
                        NoirPrimaryButton(
                            label = stringResource(R.string.home_retry_preferences),
                            onClick = {
                                onEvent(HomeEvent.RetryPreferences)
                            },
                        )
                    }
                    SignalPath(
                        route = state.route,
                        compact = compact,
                        modifier = Modifier.fillMaxWidth().padding(top = routeGap),
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeHero(
    status: HeroVisual,
    label: UiText,
    requested: Boolean,
    verifyCleanup: Boolean,
    enabled: Boolean,
    failure: UiText?,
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
    val cleanupAction = stringResource(R.string.home_cleanup_action)
    val announcement = if (verifyCleanup) {
        stringResource(R.string.home_request_with_issue, cleanupAction, failure?.resolve().orEmpty())
    } else if (failure != null) {
        stringResource(R.string.home_request_with_issue, request, failure.resolve())
    } else {
        request
    }
    val labelSpace = with(LocalDensity.current) { NoirSpacing.HeroLineHeight.toDp() }
    val extraHeight = (labelSpace - 34.dp).coerceAtLeast(0.dp)

    Box(
        Modifier
            .fillMaxWidth()
            .height(artworkHeight + extraHeight)
            .clipToBounds()
            .then(
                if (verifyCleanup) {
                    Modifier.clickable(
                        enabled = enabled,
                        role = Role.Button,
                        onClickLabel = cleanupAction,
                        interactionSource = interactions,
                        indication = null,
                        onClick = onToggle,
                    )
                } else {
                    Modifier.toggleable(
                        value = requested,
                        enabled = enabled,
                        role = Role.Switch,
                        interactionSource = interactions,
                        indication = null,
                        onValueChange = {
                            haptics.noirRequestChanged(it)
                            onToggle()
                        },
                    )
                },
            ).semantics {
                stateDescription = announcement
                liveRegion = LiveRegionMode.Polite
            },
    ) {
        LivingStrings(
            status = status,
            depth = depth,
            motion = motion,
            modifier = Modifier.fillMaxWidth().height(artworkHeight),
        )
        NoirText(
            text = label.resolve(),
            role = NoirTextRole.Hero,
            color = when (status) {
                HeroVisual.Unavailable -> NoirColors.Muted
                HeroVisual.Interrupted -> NoirColors.Warning
                HeroVisual.Awakening, HeroVisual.Waiting, HeroVisual.Releasing -> NoirColors.Violet
                else -> NoirColors.Text
            },
            textAlign = TextAlign.Center,
            textDecoration = if (focused) TextDecoration.Underline else null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = side, end = side, bottom = 56.dp),
        )
    }
}

@Composable
private fun HomeHeader(
    onEvent: (HomeEvent) -> Unit,
    showSettings: Boolean,
    modifier: Modifier = Modifier,
) {
    val bass = stringResource(R.string.wordmark_bass)
    val noir = stringResource(R.string.wordmark_noir)
    Row(modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        NoirWordmark(first = bass, last = noir, modifier = Modifier.weight(1f))
        if (showSettings) {
            NoirIconButton(
                label = stringResource(R.string.home_settings),
                onClick = { onEvent(HomeEvent.OpenSettings) },
            ) {
                NoirIcon(
                    icon = NoirIcons.Settings,
                    modifier = Modifier.size(NoirSpacing.Icon),
                    tint = NoirColors.Violet,
                )
            }
        }
    }
}
