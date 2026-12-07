package com.developersbreach.bassnoir.feature.quicksettings.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.developersbreach.bassnoir.core.navigation.NoirRoute
import com.developersbreach.bassnoir.feature.quicksettings.QuickSettingsViewModel
import com.developersbreach.bassnoir.feature.quicksettings.QuickSettingsEvent

@Composable
fun QuickSettingsRoute(viewModel: QuickSettingsViewModel, back: () -> Unit, navigate: (NoirRoute) -> Unit, addTile: ((com.developersbreach.bassnoir.feature.quicksettings.TileAddResult) -> Unit) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    QuickSettingsScreen(state, back) { event ->
        when(event) {
            QuickSettingsEvent.AddTile -> if (!state.adding) {
                viewModel.onEvent(event)
                addTile { viewModel.onEvent(QuickSettingsEvent.TileResult(it)) }
            }
            else -> viewModel.onEvent(event)
        }
    }
}
