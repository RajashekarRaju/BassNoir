package com.developersbreach.bassnoir.production.ui

import com.developersbreach.bassnoir.core.datastore.AppPreferenceRead
import com.developersbreach.bassnoir.core.datastore.AppPreferences
import com.developersbreach.bassnoir.core.datastore.AppPreferencesRepository
import com.developersbreach.bassnoir.core.datastore.PreferenceFailure
import com.developersbreach.bassnoir.core.datastore.PreferenceUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LaunchViewModelTest {

    @Test
    fun failedInitialReadDoesNotTreatUserAsNewAndRetryUsesRestoredCompletion() {
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            try {
                var reads = 0
                val repository = object : AppPreferencesRepository {

                    override val appPreferences = flow {
                        emit(
                            if (reads++ == 0) {
                                AppPreferenceRead.Failed(failure = PreferenceFailure.Read)
                            } else {
                                AppPreferenceRead.Available(
                                    value = AppPreferences(onboardingComplete = true, rememberedRequest = true),
                                )
                            },
                        )
                    }

                    override suspend fun update(
                        update: PreferenceUpdate,
                    ): PreferenceFailure? {
                        return error("Launch must not write")
                    }
                }
                val model = LaunchViewModel(repository = repository)
                runCurrent()
                assertFalse(model.state.value.loaded)
                assertEquals(PreferenceFailure.Read, model.state.value.failure)
                model.retry()
                runCurrent()
                assertTrue(model.state.value.loaded)
                assertTrue(model.state.value.complete)
                assertNull(model.state.value.failure)
            } finally {
                Dispatchers.resetMain()
            }
        }
    }
}
