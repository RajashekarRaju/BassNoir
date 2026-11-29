package com.developersbreach.bassnoir.production.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.developersbreach.bassnoir.core.navigation.NoirRoute
import com.developersbreach.bassnoir.feature.home.HomeViewModel
import com.developersbreach.bassnoir.feature.home.screen.HomeRoute
import com.developersbreach.bassnoir.feature.servicestatus.ServiceStatusViewModel
import com.developersbreach.bassnoir.feature.servicestatus.screen.ServiceStatusRoute
import com.developersbreach.bassnoir.production.domain.PlaybackStore

/** Owned by the activity ViewModel store so destination instances survive configuration changes. */
internal class DestinationModels(playback: PlaybackStore) : ViewModel() {
    private val destinations = mutableMapOf<NoirRoute, ViewModelStore>()
    private val factory = viewModelFactory {
        initializer { HomeViewModel(playback) }
        initializer { ServiceStatusViewModel(playback) }
    }

    private fun provider(route: NoirRoute) =
        ViewModelProvider.create(destinations.getOrPut(route) { ViewModelStore() }, factory)

    fun home() = provider(NoirRoute.Home)[HomeViewModel::class]
    fun serviceStatus() = provider(NoirRoute.ServiceStatus)[ServiceStatusViewModel::class]

    fun pop(route: NoirRoute) {
        destinations.remove(route)?.clear()
    }

    override fun onCleared() {
        destinations.values.forEach { it.clear() }
        destinations.clear()
    }
}

@Composable
internal fun BassNoirApp(models: DestinationModels, motion: Boolean) {
    var destination by rememberSaveable { mutableStateOf(NoirRoute.Home) }
    val screenState = rememberSaveableStateHolder()
    val back = {
        val route = destination
        route.parent?.let {
            destination = it
            screenState.removeState(route.name)
            models.pop(route)
        }
        Unit
    }
    BackHandler(enabled = destination.parent != null, onBack = back)
    screenState.SaveableStateProvider(destination.name) {
        when (destination) {
            NoirRoute.Home -> HomeRoute(models.home(), motion, navigate = { destination = it })
            NoirRoute.ServiceStatus -> ServiceStatusRoute(models.serviceStatus(), back)
        }
    }
}
