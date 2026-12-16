package com.developersbreach.bassnoir.di

import android.content.Context
import com.developersbreach.bassnoir.core.audio.di.audioModule
import com.developersbreach.bassnoir.core.datastore.di.dataStoreModule
import com.developersbreach.bassnoir.core.navigation.di.navigationModule
import com.developersbreach.bassnoir.feature.about.AboutMetadata
import com.developersbreach.bassnoir.feature.about.di.aboutModule
import com.developersbreach.bassnoir.feature.compatibility.di.compatibilityModule
import com.developersbreach.bassnoir.feature.home.di.homeModule
import com.developersbreach.bassnoir.feature.notifications.NotificationsDelivery
import com.developersbreach.bassnoir.feature.notifications.di.notificationsModule
import com.developersbreach.bassnoir.feature.onboarding.di.onboardingModule
import com.developersbreach.bassnoir.feature.quicksettings.di.quicksettingsModule
import com.developersbreach.bassnoir.feature.servicestatus.di.serviceStatusModule
import com.developersbreach.bassnoir.feature.settings.di.settingsModule
import com.developersbreach.bassnoir.production.domain.PlaybackBackend
import com.developersbreach.bassnoir.production.domain.PlaybackStore
import com.developersbreach.bassnoir.production.system.AndroidStatusNotificationSink
import com.developersbreach.bassnoir.production.system.ExpectedMediaOutput
import com.developersbreach.bassnoir.production.system.StatusNotificationCoordinator
import com.developersbreach.bassnoir.production.system.StatusNotificationSink
import com.developersbreach.bassnoir.production.ui.LaunchViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.koin.core.KoinApplication
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.koin.dsl.onClose

private val notificationScope = named("status-notification-process")

private fun appModule(): Module {
    return module {
        viewModel {
            LaunchViewModel(repository = get())
        }
        single {
            val context = get<Context>()
            val version = context.packageManager
                .getPackageInfo(context.packageName, 0)
                .versionName
            AboutMetadata(version = version)
        }
        single {
            ExpectedMediaOutput(context = get())
        }
        single(notificationScope) {
            CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        } onClose { it?.cancel() }
        single<StatusNotificationSink> { AndroidStatusNotificationSink(context = get()) }
        single {
            StatusNotificationCoordinator(
                playback = get<PlaybackStore>().state,
                preferences = get(),
                sink = get(),
                scope = get(notificationScope),
            )
        } onClose { it?.close() }
        single<NotificationsDelivery> { get<StatusNotificationCoordinator>() }
        single<PlaybackBackend> {
            variantPlaybackBackend(context = get(), output = get())
        } onClose { (it as? AutoCloseable)?.close() }
    }
}

internal fun createBassNoirGraph(
    context: Context,
    overrides: List<Module> = emptyList(),
): KoinApplication {
    return koinApplication {
        allowOverride(overrides.isNotEmpty())
        modules(
            module { single<Context> { context.applicationContext } },
            onboardingModule(),
            settingsModule(),
            notificationsModule(),
            quicksettingsModule(),
            compatibilityModule(),
            aboutModule(),
            dataStoreModule(),
            audioModule(),
            navigationModule(),
            homeModule(),
            serviceStatusModule(),
            appModule(),
        )
        modules(variantModules() + overrides)
    }
}
