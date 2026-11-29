package com.developersbreach.bassnoir.production.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.scale
import com.developersbreach.bassnoir.production.domain.PlaybackIntent
import com.developersbreach.bassnoir.production.domain.PlaybackState
import com.developersbreach.bassnoir.production.domain.PlaybackStatus
import com.developersbreach.bassnoir.production.ui.theme.NoirColors
import com.developersbreach.bassnoir.production.ui.theme.NoirTheme
import com.developersbreach.bassnoir.production.ui.theme.NoirMotion
import kotlin.math.hypot

private enum class Destination { Home, ServiceStatus }

@Composable
internal fun BassNoirApp(state: PlaybackState, dispatch: (PlaybackIntent) -> Unit, motion: Boolean) {
    var destination by rememberSaveable { mutableStateOf(Destination.Home) }
    val screenState = rememberSaveableStateHolder()
    val back = { destination = Destination.Home }
    BackHandler(enabled = destination != Destination.Home, onBack = back)
    val dormant = destination == Destination.Home &&
        (state.status == PlaybackStatus.Dormant || state.status == PlaybackStatus.Releasing)
    val backdrop = homeBackdrop(dormant, motion && destination == Destination.Home)
    NoirTheme {
        CompositionLocalProvider(LocalContentColor provides NoirColors.Text) {
            Box(
                Modifier.fillMaxSize()
                    .then(backdrop)
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.TopCenter,
            ) {
                screenState.SaveableStateProvider(destination.name) {
                    when (destination) {
                        Destination.Home -> HomeScreen(
                            state, dispatch, motion,
                            openStatus = { destination = Destination.ServiceStatus },
                        )
                        Destination.ServiceStatus -> ServiceStatusScreen(state, dispatch, back)
                    }
                }
            }
        }
    }
}

@Composable
private fun homeBackdrop(dormant: Boolean, motion: Boolean): Modifier {
    val target = if (dormant) 1f else 0f
    val mix = if (motion) {
        animateFloatAsState(target, tween(NoirMotion.RibbonTransitionMillis), label = "Home backdrop")
    } else {
        rememberUpdatedState(target)
    }
    return Modifier.drawWithCache {
        val awake = Brush.radialGradient(
            0f to NoirColors.Center, .56f to NoirColors.Background, 1f to NoirColors.Edge,
            center = Offset(.55f, .40f), radius = hypot(.55f, .60f),
        )
        val resting = Brush.radialGradient(
            0f to NoirColors.DormantCenter, .75f to NoirColors.DormantEdge,
            center = Offset(.50f, .45f), radius = hypot(.50f, .55f),
        )
        onDrawBehind {
            val opacity = mix.value
            scale(size.width, size.height, pivot = Offset.Zero) {
                if (opacity < 1f) drawRect(awake, size = Size(1f, 1f))
                if (opacity > 0f) drawRect(resting, size = Size(1f, 1f), alpha = opacity)
            }
        }
    }
}
