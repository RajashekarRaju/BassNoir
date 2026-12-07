package com.developersbreach.bassnoir.feature.compatibility.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.developersbreach.bassnoir.core.navigation.NoirRoute
import com.developersbreach.bassnoir.feature.compatibility.CompatibilityViewModel
import com.developersbreach.bassnoir.feature.compatibility.CompatibilityEvent

@Composable
fun CompatibilityRoute(viewModel: CompatibilityViewModel, back: () -> Unit, navigate: (NoirRoute) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CompatibilityScreen(state, back) { event ->
        when(event) {
            is CompatibilityEvent.Navigate -> navigate(event.destination)
        }
    }
}
