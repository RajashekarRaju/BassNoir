package com.developersbreach.bassnoir.feature.servicestatus.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.developersbreach.bassnoir.feature.servicestatus.ServiceStatusEvent
import com.developersbreach.bassnoir.feature.servicestatus.ServiceStatusViewModel

@Composable
fun ServiceStatusRoute(
    viewModel: ServiceStatusViewModel,
    back: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ServiceStatusScreen(state = state) { event ->
        when (event) {
            ServiceStatusEvent.Back -> back()
            ServiceStatusEvent.DisableRequest -> viewModel.onEvent(event)
        }
    }
}
