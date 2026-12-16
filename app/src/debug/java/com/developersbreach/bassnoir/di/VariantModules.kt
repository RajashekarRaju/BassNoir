package com.developersbreach.bassnoir.di

import android.content.Context
import android.media.audiofx.AudioEffect
import android.os.Build
import com.developersbreach.bassnoir.feasibility.di.diagnosticsModule
import com.developersbreach.bassnoir.production.audio.AudioExecutionHost
import com.developersbreach.bassnoir.production.audio.SessionPlaybackBackend
import com.developersbreach.bassnoir.production.backend.UnavailablePlaybackBackend
import com.developersbreach.bassnoir.production.domain.PlaybackBackend
import com.developersbreach.bassnoir.production.system.ExpectedMediaOutput
import org.koin.core.Koin
import org.koin.core.module.Module
import org.koin.core.scope.Scope
import org.koin.dsl.module

internal fun variantModules(): List<Module> {
    return listOf(
        diagnosticsModule(),
        module { single { AudioExecutionHost(context = get()) } },
    )
}

internal fun Scope.variantPlaybackBackend(
    context: Context,
    output: ExpectedMediaOutput,
): PlaybackBackend {
    val supported = Build.VERSION.SDK_INT >= 33 && runCatching {
        AudioEffect.queryEffects()?.any { it.type == AudioEffect.EFFECT_TYPE_DYNAMICS_PROCESSING } == true
    }.getOrDefault(false)
    if (!supported) return UnavailablePlaybackBackend(expectedRoute = output.route)
    return SessionPlaybackBackend(
        context = context,
        expectedRoute = output.route,
        execution = get(),
        journal = legacySessionJournal(files = context.filesDir),
    )
}

internal fun variantActivityVisibility(
    graph: Koin,
    visible: Boolean,
) {
    graph.get<AudioExecutionHost>().activityVisible = visible
}
