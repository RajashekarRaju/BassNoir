package com.developersbreach.bassnoir.feature.onboarding

import com.developersbreach.bassnoir.core.datastore.AppPreferenceRead
import com.developersbreach.bassnoir.core.datastore.AppPreferences
import com.developersbreach.bassnoir.core.datastore.AppPreferencesRepository
import com.developersbreach.bassnoir.core.datastore.PreferenceFailure
import com.developersbreach.bassnoir.core.datastore.PreferenceUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {

    @Test
    fun onlyReadyCanCompleteAndCompletionWaitsForSuccessfulPersistence() {
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            try {
                val repository = Repository()
                val welcome = OnboardingViewModel(repository = repository, step = OnboardingStep.Welcome)
                welcome.onEvent(OnboardingEvent.Complete)
                runCurrent()
                assertEquals(0, repository.writes)
                val ready = OnboardingViewModel(repository = repository, step = OnboardingStep.Ready)
                ready.onEvent(OnboardingEvent.Complete)
                assertTrue(ready.state.value.saving)
                assertFalse(ready.state.value.completed)
                runCurrent()
                assertFalse(ready.state.value.completed)
                assertNotNull(ready.state.value.failure)
                repository.failure = null
                ready.onEvent(OnboardingEvent.Complete)
                runCurrent()
                assertTrue(ready.state.value.completed)
                ready.onEvent(OnboardingEvent.Complete)
                runCurrent()
                assertEquals(2, repository.writes)
            } finally {
                Dispatchers.resetMain()
            }
        }
    }

    @Test
    fun corruptionPreservesStorageAndDisablesFurtherCompletionAttempts() {
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            try {
                val repository = Repository().apply { failure = PreferenceFailure.Corruption }
                val ready = OnboardingViewModel(repository = repository, step = OnboardingStep.Ready)
                ready.onEvent(OnboardingEvent.Complete)
                runCurrent()
                assertFalse(ready.state.value.completed)
                assertFalse(ready.state.value.canRetry)
                ready.onEvent(OnboardingEvent.Complete)
                runCurrent()
                assertEquals(1, repository.writes)
            } finally {
                Dispatchers.resetMain()
            }
        }
    }

    private class Repository : AppPreferencesRepository {

        override val appPreferences = flowOf(AppPreferenceRead.Available(value = AppPreferences()))
        var failure: PreferenceFailure? = PreferenceFailure.Write
        var writes = 0

        override suspend fun update(
            update: PreferenceUpdate,
        ): PreferenceFailure? {
            writes++
            return failure
        }
    }
}
