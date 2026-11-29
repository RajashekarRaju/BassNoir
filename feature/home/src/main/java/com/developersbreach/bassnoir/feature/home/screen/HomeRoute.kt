package com.developersbreach.bassnoir.feature.home.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.developersbreach.bassnoir.core.navigation.NoirRoute
import com.developersbreach.bassnoir.feature.home.HomeEvent
import com.developersbreach.bassnoir.feature.home.HomeViewModel

@Composable
fun HomeRoute(viewModel: HomeViewModel, motion: Boolean, navigate: (NoirRoute) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HomeScreen(state, motion) { event ->
        when (event) {
            HomeEvent.OpenServiceStatus -> navigate(NoirRoute.ServiceStatus)
            HomeEvent.ToggleRequest, is HomeEvent.ChangeDepth -> viewModel.onEvent(event)
        }
    }
}
