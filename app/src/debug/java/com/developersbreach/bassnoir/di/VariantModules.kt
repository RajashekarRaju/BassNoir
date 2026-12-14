package com.developersbreach.bassnoir.di

import android.content.Context
import com.developersbreach.bassnoir.feasibility.di.diagnosticsModule
import com.developersbreach.bassnoir.feasibility.session.SupervisedPlaybackBackend
import com.developersbreach.bassnoir.production.domain.PlaybackBackend
import com.developersbreach.bassnoir.production.system.ExpectedMediaOutput
import org.koin.core.module.Module

internal fun variantModules(): List<Module> {
    return listOf(diagnosticsModule())
}

internal fun variantPlaybackBackend(
    context: Context,
    output: ExpectedMediaOutput,
): PlaybackBackend {
    return SupervisedPlaybackBackend(context = context, expectedRoute = output.route)
}
