package com.developersbreach.bassnoir.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.tooling.preview.Preview
import com.developersbreach.bassnoir.feature.home.screen.HomeScreen
import com.developersbreach.bassnoir.production.backend.PreviewPlaybackBackend
import com.developersbreach.bassnoir.production.domain.ExpectedRoute
import com.developersbreach.bassnoir.production.domain.PlaybackIntent
import com.developersbreach.bassnoir.production.domain.PlaybackState
import com.developersbreach.bassnoir.production.domain.PlaybackStore
import kotlinx.coroutines.Dispatchers

private val headphones = ExpectedRoute.Output(
    kind = ExpectedRoute.Kind.Headphones,
    name = "Bose QuietComfort Ultra Headphones",
    bluetooth = true,
)
private val speaker = ExpectedRoute.Output(kind = ExpectedRoute.Kind.Speaker, name = "JBL Flip 6", bluetooth = true)

@Preview(name = "home_active", widthDp = 390, heightDp = 780)
@Composable
fun HomeActive() {
    PreviewHome(route = headphones, awake = true)
}

@Preview(name = "home_off", widthDp = 390, heightDp = 780)
@Composable
fun HomeOff() {
    PreviewHome(route = headphones, awake = false)
}

@Preview(name = "home_route_bt_speaker", widthDp = 390, heightDp = 780)
@Composable
fun HomeBluetoothSpeaker() {
    PreviewHome(route = speaker, awake = true)
}

@Composable
private fun PreviewHome(
    route: ExpectedRoute,
    awake: Boolean,
) {
    val scope = rememberCoroutineScope { Dispatchers.Main.immediate }
    val store = remember(route, awake, scope) {
        PlaybackStore(backend = PreviewPlaybackBackend(route = route), scope = scope).also {
            if (awake) {
                it.dispatch(PlaybackIntent.Toggle)
            }
        }
    }
    val state by store.state.collectAsState()
    HomeScreen(state = state.toHomeState(), motion = false) { event ->
        when (event) {
            HomeEvent.ToggleRequest -> store.dispatch(PlaybackIntent.Toggle)

            is HomeEvent.ChangeDepth -> store.dispatch(PlaybackIntent.SetDepth(depth = event.percent))

            HomeEvent.FinishDepth -> store.dispatch(PlaybackIntent.FinishDepth)

            HomeEvent.RetryPreferences -> store.dispatch(PlaybackIntent.RetryPreferences)

            HomeEvent.OpenSettings,
            HomeEvent.OpenMonitoringSettings,
            -> Unit
        }
    }
}

@Composable
fun PreviewHomeSnapshot(
    state: PlaybackState,
) {
    HomeScreen(state = state.toHomeState(), motion = false, onEvent = {})
}
