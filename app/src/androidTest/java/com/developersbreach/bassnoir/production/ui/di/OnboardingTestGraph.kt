package com.developersbreach.bassnoir.production.ui.di

import androidx.test.platform.app.InstrumentationRegistry
import com.developersbreach.bassnoir.core.datastore.AppPreferencesRepository
import com.developersbreach.bassnoir.core.datastore.DepthPreferences
import com.developersbreach.bassnoir.core.datastore.DepthPreferencesRepository
import com.developersbreach.bassnoir.core.datastore.PreferenceFailure
import com.developersbreach.bassnoir.core.datastore.PreferenceRead
import com.developersbreach.bassnoir.di.createBassNoirGraph
import com.developersbreach.bassnoir.production.backend.UnavailablePlaybackBackend
import com.developersbreach.bassnoir.production.domain.PlaybackBackend
import kotlinx.coroutines.flow.flowOf
import org.koin.core.KoinApplication
import org.koin.dsl.module

internal fun onboardingTestGraph(
    preferences: AppPreferencesRepository,
    backend: PlaybackBackend = UnavailablePlaybackBackend(),
): KoinApplication {
    return createBassNoirGraph(
        context = InstrumentationRegistry.getInstrumentation().targetContext,
        overrides = listOf(
            module {
                single<AppPreferencesRepository> { preferences }
                single<DepthPreferencesRepository> {
                    object : DepthPreferencesRepository {

                        private val depth = PreferenceRead.Available(preferences = DepthPreferences())
                        override val preferences = flowOf<PreferenceRead>(depth)

                        override suspend fun save(
                            value: DepthPreferences,
                        ): PreferenceFailure? {
                            return null
                        }
                    }
                }
                single<PlaybackBackend> { backend }
            },
        ),
    )
}
