package com.developersbreach.bassnoir.feature.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.developersbreach.bassnoir.core.navigation.NoirRoute
import com.developersbreach.bassnoir.feature.settings.SettingsEvent
import com.developersbreach.bassnoir.feature.settings.SettingsViewModel

@Composable
fun SettingsRoute(
    viewModel: SettingsViewModel,
    back: () -> Unit,
    navigate: (NoirRoute) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SettingsScreen(state = state, back = back) { event ->
        when (event) {
            is SettingsEvent.Navigate -> navigate(event.destination)
            else -> viewModel.onEvent(event)
        }
    }
}
