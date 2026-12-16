package com.developersbreach.bassnoir.production.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.developersbreach.bassnoir.BassNoirApplication
import com.developersbreach.bassnoir.core.datastore.DepthPreferencesRepository
import com.developersbreach.bassnoir.core.navigation.DestinationModels
import com.developersbreach.bassnoir.core.navigation.NoirRoute
import com.developersbreach.bassnoir.production.audio.SessionPlaybackBackend
import com.developersbreach.bassnoir.production.backend.UnavailablePlaybackBackend
import com.developersbreach.bassnoir.production.domain.PlaybackBackend
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.PlaybackStore
import com.developersbreach.bassnoir.production.ui.di.onboardingTestGraph
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KoinGraphTest {

    @Test
    fun processBindingsAreUniqueAndDestinationOwnersControlLifetime() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = instrumentation.targetContext.applicationContext as BassNoirApplication
        instrumentation.runOnMainSync {
            val graph = app.dependencies
            val processStore = graph.get<PlaybackStore>()
            val repository = graph.get<DepthPreferencesRepository>()
            assertSame(processStore, graph.get<PlaybackStore>())
            assertSame(repository, graph.get<DepthPreferencesRepository>())
            val backend = graph.get<PlaybackBackend>()
            assertTrue(backend is UnavailablePlaybackBackend || backend is SessionPlaybackBackend)
            assertSame(backend, graph.get<PlaybackBackend>())
            assertTrue(backend.requiresMonitoringPermission == (backend is SessionPlaybackBackend))
            assertTrue(processStore.state.value.request == PlaybackRequest.Dormant)

            val override = UnavailablePlaybackBackend()
            val replacementGraph = onboardingTestGraph(preferences = TestAppPreferences(), backend = override)
            try {
                assertSame(override, replacementGraph.koin.get<PlaybackBackend>())
                assertNotSame(processStore, replacementGraph.koin.get<PlaybackStore>())
                val routes = replacementGraph.koin.get<DestinationModels>()
                val home = routes.owner(NoirRoute.Home)
                assertSame(home, routes.owner(NoirRoute.Home))
                val details = routes.owner(NoirRoute.ServiceStatus)
                routes.pop(NoirRoute.ServiceStatus)
                assertSame(home, routes.owner(NoirRoute.Home))
                assertNotSame(details, routes.owner(NoirRoute.ServiceStatus))
            } finally {
                replacementGraph.close()
            }
        }
    }
}
