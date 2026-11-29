package com.developersbreach.bassnoir.production.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import com.developersbreach.bassnoir.core.navigation.DestinationModels
import com.developersbreach.bassnoir.core.navigation.NoirRoute
import com.developersbreach.bassnoir.core.navigation.NoirNavigation
import com.developersbreach.bassnoir.feature.home.HomeViewModel
import com.developersbreach.bassnoir.feature.home.screen.HomeRoute
import com.developersbreach.bassnoir.feature.servicestatus.ServiceStatusViewModel
import com.developersbreach.bassnoir.feature.servicestatus.screen.ServiceStatusRoute

import org.koin.core.KoinApplication
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun BassNoirApp(graph: KoinApplication, motion: Boolean) {
    KoinIsolatedContext(graph) {
        BassNoirNavHost(koinViewModel(), motion)
    }
}

@Composable
private fun BassNoirNavHost(models: DestinationModels, motion: Boolean) {
    var destination by rememberSaveable { mutableStateOf(NoirRoute.Home) }
    val screenState = rememberSaveableStateHolder()
    val back = {
        val route = destination
        NoirNavigation.back(route)?.let {
            destination = it
            screenState.removeState(route.name)
            models.pop(route)
        }
        Unit
    }
    BackHandler(enabled = NoirNavigation.back(destination) != null, onBack = back)
    screenState.SaveableStateProvider(destination.name) {
        when (destination) {
            NoirRoute.Home -> HomeRoute(koinViewModel<HomeViewModel>(viewModelStoreOwner = models.owner(destination)), motion, navigate = { destination = NoirNavigation.navigate(destination, it) })
            NoirRoute.ServiceStatus -> ServiceStatusRoute(koinViewModel<ServiceStatusViewModel>(viewModelStoreOwner = models.owner(destination)), back)
        }
    }
}
