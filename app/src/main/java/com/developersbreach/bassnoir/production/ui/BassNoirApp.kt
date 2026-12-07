package com.developersbreach.bassnoir.production.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.res.stringResource
import com.developersbreach.bassnoir.production.system.addBassNoirTile
import com.developersbreach.bassnoir.production.system.openNotificationSettings
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.developersbreach.bassnoir.R
import com.developersbreach.bassnoir.core.designsystem.*
import com.developersbreach.bassnoir.core.navigation.*
import com.developersbreach.bassnoir.feature.home.HomeViewModel
import com.developersbreach.bassnoir.feature.home.screen.HomeRoute
import com.developersbreach.bassnoir.feature.servicestatus.ServiceStatusViewModel
import com.developersbreach.bassnoir.feature.servicestatus.screen.ServiceStatusRoute
import com.developersbreach.bassnoir.feature.onboarding.*
import com.developersbreach.bassnoir.feature.onboarding.screen.OnboardingRoute
import com.developersbreach.bassnoir.feature.settings.SettingsViewModel
import com.developersbreach.bassnoir.feature.settings.screen.SettingsRoute
import com.developersbreach.bassnoir.feature.notifications.NotificationsViewModel
import com.developersbreach.bassnoir.feature.notifications.screen.NotificationsRoute
import com.developersbreach.bassnoir.feature.quicksettings.QuickSettingsViewModel
import com.developersbreach.bassnoir.feature.quicksettings.screen.QuickSettingsRoute
import com.developersbreach.bassnoir.feature.compatibility.CompatibilityViewModel
import com.developersbreach.bassnoir.feature.compatibility.screen.CompatibilityRoute
import com.developersbreach.bassnoir.feature.about.AboutViewModel
import com.developersbreach.bassnoir.feature.about.screen.AboutRoute
import org.koin.core.KoinApplication
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun BassNoirApp(graph: KoinApplication, motion: Boolean, nativeDestination: NoirRoute? = null, onNativeDestinationHandled: () -> Unit = {}) {
    KoinIsolatedContext(graph) { BassNoirNavHost(koinViewModel(), koinViewModel(), motion, nativeDestination, onNativeDestinationHandled) }
}

@Composable
private fun BassNoirNavHost(models: DestinationModels, launch: LaunchViewModel, motion: Boolean, nativeDestination: NoirRoute?, onNativeDestinationHandled: () -> Unit) {
    val activity = checkNotNull(androidx.activity.compose.LocalActivity.current)
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    val permissionEnabled = remember(lifecycleState) { activity.getSystemService(android.app.NotificationManager::class.java)?.areNotificationsEnabled() == true }
    val startup by launch.state.collectAsStateWithLifecycle()
    var stack by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    val screenState = rememberSaveableStateHolder()
    LaunchedEffect(startup.loaded, startup.complete) {
        if (startup.loaded && (stack.isEmpty() || (startup.complete && NoirNavigation.parse(stack.last())?.onboarding == true))) {
            stack.forEach { name -> NoirNavigation.parse(name)?.let(models::pop); screenState.removeState(name) }
            stack = arrayListOf(if (startup.complete) NoirRoute.Home.name else NoirRoute.Welcome.name)
        }
    }
    LaunchedEffect(startup.loaded, startup.complete, nativeDestination) {
        if (startup.loaded && startup.complete && nativeDestination in setOf(NoirRoute.ServiceStatus, NoirRoute.QuickSettings)) {
            val target = requireNotNull(nativeDestination)
            stack.forEach { NoirNavigation.parse(it)?.let(models::pop); screenState.removeState(it) }
            stack = if (target == NoirRoute.QuickSettings) arrayListOf(NoirRoute.Home.name, NoirRoute.Settings.name, target.name)
                else arrayListOf(NoirRoute.Home.name, target.name)
            onNativeDestinationHandled()
        }
    }
    if (!startup.loaded || stack.isEmpty()) {
        NoirSupportScreen(stringResource(R.string.app_name), stringResource(R.string.app_back), {}) {
            NoirNotice(stringResource(if (startup.failure == null) R.string.app_loading else R.string.app_storage_failure), warning = startup.failure != null)
            if (startup.failure?.canRetryStorage == true) NoirPrimaryButton(stringResource(R.string.app_retry), launch::retry)
        }
        return
    }
    val restoredRoutes = NoirNavigation.restore(stack, startup.complete)
    LaunchedEffect(stack, startup.complete) {
        val restoredNames = restoredRoutes.map { it.name }
        if (stack != restoredNames) stack = restoredNames
    }
    val destination = restoredRoutes.last()
    val back = {
        if (stack.size > 1) {
            models.pop(destination)
            screenState.removeState(destination.name)
            stack = ArrayList(stack.dropLast(1))
        }
        Unit
    }
    val navigate: (NoirRoute) -> Unit = { target ->
        val next = NoirNavigation.push(restoredRoutes, target)
        (restoredRoutes - next.toSet()).forEach { models.pop(it); screenState.removeState(it.name) }
        stack = ArrayList(next.map { it.name })
    }
    BackHandler(enabled = stack.size > 1, onBack = back)
    screenState.SaveableStateProvider(destination.name) {
        val owner = models.owner(destination)
        when (destination) {
            NoirRoute.Home -> HomeRoute(koinViewModel<HomeViewModel>(viewModelStoreOwner = owner), motion, navigate)
            NoirRoute.ServiceStatus -> ServiceStatusRoute(koinViewModel<ServiceStatusViewModel>(viewModelStoreOwner = owner), back)
            NoirRoute.Settings -> SettingsRoute(koinViewModel<SettingsViewModel>(viewModelStoreOwner = owner), back, navigate)
            NoirRoute.Notifications -> NotificationsRoute(koinViewModel<NotificationsViewModel>(viewModelStoreOwner = owner), back, navigate, activity::openNotificationSettings, permissionEnabled)
            NoirRoute.QuickSettings -> QuickSettingsRoute(koinViewModel<QuickSettingsViewModel>(viewModelStoreOwner = owner), back, navigate, activity::addBassNoirTile)
            NoirRoute.Compatibility -> CompatibilityRoute(koinViewModel<CompatibilityViewModel>(viewModelStoreOwner = owner), back, navigate)
            NoirRoute.About -> AboutRoute(koinViewModel<AboutViewModel>(viewModelStoreOwner = owner), back, navigate)
            else -> {
                val step = when (destination) {
                    NoirRoute.Welcome -> OnboardingStep.Welcome
                    NoirRoute.OnboardingCompatibility -> OnboardingStep.Compatibility
                    NoirRoute.Permissions -> OnboardingStep.Permissions
                    else -> OnboardingStep.Ready
                }
                OnboardingRoute(koinViewModel<OnboardingViewModel>(viewModelStoreOwner = owner, parameters = { parametersOf(step) }), back) {
                    navigate(when (destination) {
                        NoirRoute.Welcome -> NoirRoute.OnboardingCompatibility
                        NoirRoute.OnboardingCompatibility -> NoirRoute.Permissions
                        else -> NoirRoute.Ready
                    })
                }
            }
        }
    }
}
