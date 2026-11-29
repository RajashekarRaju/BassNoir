package com.developersbreach.bassnoir.di

import android.content.Context
import com.developersbreach.bassnoir.core.audio.di.audioModule
import com.developersbreach.bassnoir.core.datastore.di.dataStoreModule
import com.developersbreach.bassnoir.feature.home.di.homeModule
import com.developersbreach.bassnoir.feature.servicestatus.di.serviceStatusModule
import com.developersbreach.bassnoir.production.backend.UnavailablePlaybackBackend
import com.developersbreach.bassnoir.production.domain.PlaybackBackend
import com.developersbreach.bassnoir.core.navigation.di.navigationModule
import org.koin.core.module.Module
import org.koin.dsl.koinApplication
import org.koin.dsl.module

private fun appModule() = module {
    single<PlaybackBackend> { UnavailablePlaybackBackend() }
}

internal fun createBassNoirGraph(context: Context, overrides: List<Module> = emptyList()) = koinApplication {
    allowOverride(overrides.isNotEmpty())
    modules(
        module { single<Context> { context.applicationContext } },
        dataStoreModule(), audioModule(), navigationModule(), homeModule(), serviceStatusModule(), appModule(),
    )
    modules(variantModules() + overrides)
}
