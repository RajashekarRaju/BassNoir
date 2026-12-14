package com.developersbreach.bassnoir.di

import android.content.Context
import com.developersbreach.bassnoir.production.backend.UnavailablePlaybackBackend
import com.developersbreach.bassnoir.production.domain.PlaybackBackend
import com.developersbreach.bassnoir.production.system.ExpectedMediaOutput
import org.koin.core.module.Module

internal fun variantModules(): List<Module> {
    return emptyList()
}

internal fun variantPlaybackBackend(
    context: Context,
    output: ExpectedMediaOutput,
): PlaybackBackend {
    return UnavailablePlaybackBackend(expectedRoute = output.route)
}
