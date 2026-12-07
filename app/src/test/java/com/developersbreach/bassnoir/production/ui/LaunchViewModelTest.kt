package com.developersbreach.bassnoir.production.ui

import com.developersbreach.bassnoir.core.datastore.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LaunchViewModelTest {
    @Test fun failedInitialReadDoesNotTreatUserAsNewAndRetryUsesRestoredCompletion() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            var reads = 0
            val repository = object : AppPreferencesRepository {
                override val appPreferences = flow {
                    emit(if (reads++ == 0) AppPreferenceRead.Failed(PreferenceFailure.Read)
                        else AppPreferenceRead.Available(AppPreferences(onboardingComplete = true, rememberedRequest = true)))
                }
                override suspend fun update(update: PreferenceUpdate): PreferenceFailure? = error("Launch must not write")
            }
            val model = LaunchViewModel(repository)
            runCurrent()
            assertFalse(model.state.value.loaded)
            assertEquals(PreferenceFailure.Read, model.state.value.failure)
            model.retry()
            runCurrent()
            assertTrue(model.state.value.loaded)
            assertTrue(model.state.value.complete)
            assertNull(model.state.value.failure)
        } finally { Dispatchers.resetMain() }
    }
}
