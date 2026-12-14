package com.developersbreach.bassnoir.feature.settings

import com.developersbreach.bassnoir.core.datastore.AppPreferenceRead
import com.developersbreach.bassnoir.core.datastore.AppPreferences
import com.developersbreach.bassnoir.core.datastore.AppPreferencesRepository
import com.developersbreach.bassnoir.core.datastore.PreferenceFailure
import com.developersbreach.bassnoir.core.datastore.PreferenceUpdate
import com.developersbreach.bassnoir.production.domain.ExpectedRoute
import com.developersbreach.bassnoir.production.domain.PlaybackBackend
import com.developersbreach.bassnoir.production.domain.PlaybackCommand
import com.developersbreach.bassnoir.production.domain.PlaybackStore
import com.developersbreach.bassnoir.production.domain.ProcessingEvidence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    @Test
    fun writeFailureRetainsSavedValuesAndRetryReloadsWithoutFabricatingSuccess() {
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            try {
                val repository = Repository()
                val backend = object : PlaybackBackend {

                    override val processing = MutableStateFlow(
                        ProcessingEvidence(),
                    )
                    override val expectedRoute = MutableStateFlow<ExpectedRoute>(ExpectedRoute.Unknown)

                    override fun submit(
                        command: PlaybackCommand,
                    ) {}
                }
                val model = SettingsViewModel(
                    repository = repository,
                    store = PlaybackStore(backend = backend, scope = backgroundScope),
                )
                runCurrent()
                assertFalse(model.state.value.loading)
                repository.failure = PreferenceFailure.Write
                model.onEvent(SettingsEvent.Update(value = PreferenceUpdate.ShowDepthInStatus(enabled = false)))
                runCurrent()
                assertNotNull(model.state.value.failure)
                assertTrue(model.state.value.preferences.showDepthInStatus)
                model.onEvent(SettingsEvent.Retry)
                runCurrent()
                assertNull(model.state.value.failure)
                repository.failure = null
                model.onEvent(SettingsEvent.Update(value = PreferenceUpdate.ShowDepthInStatus(enabled = false)))
                runCurrent()
                assertFalse(model.state.value.preferences.showDepthInStatus)
                repository.read.value = AppPreferenceRead.Failed(failure = PreferenceFailure.Corruption)
                runCurrent()
                assertFalse(model.state.value.canRetry)
                model.onEvent(SettingsEvent.Update(value = PreferenceUpdate.ShowDepthInStatus(enabled = true)))
                runCurrent()
                assertFalse(model.state.value.preferences.showDepthInStatus)
                assertNotNull(model.state.value.failure)
            } finally {
                Dispatchers.resetMain()
            }
        }
    }

    private class Repository : AppPreferencesRepository {

        val read = MutableStateFlow<AppPreferenceRead>(AppPreferenceRead.Available(value = AppPreferences()))
        override val appPreferences = read
        var failure: PreferenceFailure? = null

        override suspend fun update(
            update: PreferenceUpdate,
        ): PreferenceFailure? {
            if (failure == null && update is PreferenceUpdate.ShowDepthInStatus) {
                read.value = AppPreferenceRead.Available(value = AppPreferences(showDepthInStatus = update.enabled))
            }
            return failure
        }
    }
}
