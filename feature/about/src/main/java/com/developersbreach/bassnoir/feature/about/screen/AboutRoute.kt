package com.developersbreach.bassnoir.feature.about.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.developersbreach.bassnoir.core.navigation.NoirRoute
import com.developersbreach.bassnoir.feature.about.AboutEvent
import com.developersbreach.bassnoir.feature.about.AboutViewModel

@Composable
fun AboutRoute(
    viewModel: AboutViewModel,
    back: () -> Unit,
    navigate: (NoirRoute) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AboutScreen(state = state, back = back) { event ->
        when (event) {
            is AboutEvent.Navigate -> navigate(event.destination)
        }
    }
}
