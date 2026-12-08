package com.developersbreach.bassnoir.feature.notifications.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.developersbreach.bassnoir.core.navigation.NoirRoute
import com.developersbreach.bassnoir.feature.notifications.NotificationsEvent
import com.developersbreach.bassnoir.feature.notifications.NotificationsViewModel

@Composable
fun NotificationsRoute(
    viewModel: NotificationsViewModel,
    back: () -> Unit,
    navigate: (NoirRoute) -> Unit,
    openSystemSettings: () -> Boolean,
    permissionEnabled: Boolean,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(permissionEnabled) {
        viewModel.onEvent(NotificationsEvent.PermissionChanged(enabled = permissionEnabled))
    }
    NotificationsScreen(state = state, back = back) { event ->
        when (event) {
            NotificationsEvent.OpenSystemSettings -> {
                viewModel.onEvent(NotificationsEvent.SystemResult(success = openSystemSettings()))
            }

            is NotificationsEvent.Navigate -> {
                navigate(event.destination)
            }

            else -> {
                viewModel.onEvent(event)
            }
        }
    }
}
