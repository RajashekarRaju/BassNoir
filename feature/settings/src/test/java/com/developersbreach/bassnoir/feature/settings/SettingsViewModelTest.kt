package com.developersbreach.bassnoir.feature.settings

import com.developersbreach.bassnoir.core.datastore.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @Test fun writeFailureRetainsSavedValuesAndRetryReloadsWithoutFabricatingSuccess() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repository = Repository()
            val backend = object : com.developersbreach.bassnoir.production.domain.PlaybackBackend {
                override val processing = MutableStateFlow(com.developersbreach.bassnoir.production.domain.ProcessingEvidence())
                override val expectedRoute = MutableStateFlow<com.developersbreach.bassnoir.production.domain.ExpectedRoute>(com.developersbreach.bassnoir.production.domain.ExpectedRoute.Unknown)
                override fun submit(command: com.developersbreach.bassnoir.production.domain.PlaybackCommand) = Unit
            }
            val model = SettingsViewModel(repository, com.developersbreach.bassnoir.production.domain.PlaybackStore(backend, backgroundScope))
            runCurrent()
            assertFalse(model.state.value.loading)
            repository.failure = PreferenceFailure.Write
            model.onEvent(SettingsEvent.Update(PreferenceUpdate.ShowDepthInStatus(false)))
            runCurrent()
            assertNotNull(model.state.value.failure)
            assertTrue(model.state.value.preferences.showDepthInStatus)
            model.onEvent(SettingsEvent.Retry)
            runCurrent()
            assertNull(model.state.value.failure)
            repository.failure = null
            model.onEvent(SettingsEvent.Update(PreferenceUpdate.ShowDepthInStatus(false)))
            runCurrent()
            assertFalse(model.state.value.preferences.showDepthInStatus)
            repository.read.value = AppPreferenceRead.Failed(PreferenceFailure.Corruption)
            runCurrent()
            assertFalse(model.state.value.canRetry)
            assertNotNull(model.state.value.failure)
        } finally { Dispatchers.resetMain() }
    }
    private class Repository : AppPreferencesRepository {
        val read = MutableStateFlow<AppPreferenceRead>(AppPreferenceRead.Available(AppPreferences()))
        override val appPreferences = read
        var failure: PreferenceFailure? = null
        override suspend fun update(update: PreferenceUpdate): PreferenceFailure? {
            if (failure == null && update is PreferenceUpdate.ShowDepthInStatus)
                read.value = AppPreferenceRead.Available(AppPreferences(showDepthInStatus = update.enabled))
            return failure
        }
    }
}
