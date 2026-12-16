package com.developersbreach.bassnoir.di

import android.content.Context
import com.developersbreach.bassnoir.production.backend.UnavailablePlaybackBackend
import com.developersbreach.bassnoir.production.domain.PlaybackBackend
import com.developersbreach.bassnoir.production.system.ExpectedMediaOutput
import org.koin.core.Koin
import org.koin.core.module.Module
import org.koin.core.scope.Scope

internal fun variantModules(): List<Module> {
    return emptyList()
}

internal fun Scope.variantPlaybackBackend(
    context: Context,
    output: ExpectedMediaOutput,
): PlaybackBackend {
    return UnavailablePlaybackBackend(expectedRoute = output.route)
}

@Suppress("UNUSED_PARAMETER")
internal fun variantActivityVisibility(
    graph: Koin,
    visible: Boolean,
) {
    // Release has no audio execution host.
}
