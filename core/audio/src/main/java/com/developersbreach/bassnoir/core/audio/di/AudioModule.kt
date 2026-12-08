package com.developersbreach.bassnoir.core.audio.di

import com.developersbreach.bassnoir.production.domain.PlaybackStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module
import org.koin.dsl.onClose

private val playbackScope = named("playback-process")

fun audioModule(): Module {
    return module {
        single(playbackScope) {
            CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        } onClose {
            it?.cancel()
        }
        single {
            PlaybackStore(backend = get(), scope = get(playbackScope), preferences = get(), appPreferences = get())
        }
    }
}
