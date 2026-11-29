package com.developersbreach.bassnoir.production.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import com.developersbreach.bassnoir.production.domain.PlaybackIntent
import com.developersbreach.bassnoir.production.domain.PlaybackState
import com.developersbreach.bassnoir.production.ui.theme.NoirColors
import com.developersbreach.bassnoir.production.ui.theme.NoirTheme

private enum class Destination { Home, ServiceStatus }

@Composable
internal fun BassNoirApp(state: PlaybackState, dispatch: (PlaybackIntent) -> Unit, motion: Boolean) {
    var destination by rememberSaveable { mutableStateOf(Destination.Home) }
    val screenState = rememberSaveableStateHolder()
    val back = { destination = Destination.Home }
    BackHandler(enabled = destination != Destination.Home, onBack = back)
    NoirTheme {
        CompositionLocalProvider(LocalContentColor provides NoirColors.Text) {
            Box(
                Modifier.fillMaxSize()
                    .background(Brush.radialGradient(
                        0f to NoirColors.Center, .72f to NoirColors.Background, 1f to NoirColors.Edge,
                    ))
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
