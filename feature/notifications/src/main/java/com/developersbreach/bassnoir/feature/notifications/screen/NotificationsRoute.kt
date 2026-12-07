package com.developersbreach.bassnoir.feature.notifications.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.developersbreach.bassnoir.core.navigation.NoirRoute
import com.developersbreach.bassnoir.feature.notifications.NotificationsViewModel
import com.developersbreach.bassnoir.feature.notifications.NotificationsEvent

@Composable
fun NotificationsRoute(viewModel: NotificationsViewModel, back: () -> Unit, navigate: (NoirRoute) -> Unit, openSystemSettings: () -> Boolean, permissionEnabled: Boolean) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(permissionEnabled) { viewModel.onEvent(NotificationsEvent.PermissionChanged(permissionEnabled)) }
    NotificationsScreen(state, back) { event ->
        when(event) {
            NotificationsEvent.OpenSystemSettings -> viewModel.onEvent(NotificationsEvent.SystemResult(openSystemSettings()))
            is NotificationsEvent.Navigate -> navigate(event.destination)
            else -> viewModel.onEvent(event)
        }
    }
}
