package com.developersbreach.bassnoir.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AppPreferencesTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun atomicIndependentUpdatesSurviveReopeningAndNeverRestoreAuthorization() {
        runTest {
            val file = folder.root.resolve("app.preferences_pb")

            suspend fun open(
                block: suspend (DataStoreAppPreferences, DataStoreDepthPreferences) -> Unit,
            ) {
                val job = SupervisorJob()
                val data = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file }
                try {
                    block(DataStoreAppPreferences(store = data) {}, DataStoreDepthPreferences(store = data) {})
                } finally {
                    job.cancelAndJoin()
                }
            }
            open { app, depth ->
                coroutineScope {
                    launch {
                        assertNull(app.update(PreferenceUpdate.NotificationRequestHistory(denialObserved = true)))
                    }
                    launch {
                        assertNull(app.update(PreferenceUpdate.CompleteOnboarding))
                    }
                    launch {
                        assertNull(app.update(PreferenceUpdate.ShowDepthInStatus(enabled = false)))
                    }
                    launch {
                        assertNull(depth.save(DepthPreferences(preferredDepth = 39)))
                    }
                    launch {
                        assertNull(app.update(PreferenceUpdate.RememberedRequest(requested = true)))
                    }
                }
            }
            open { app, depth ->
                val saved = (app.appPreferences.first() as AppPreferenceRead.Available).value
                assertTrue(saved.onboardingComplete)
                assertTrue(saved.notificationRequested)
                assertTrue(saved.notificationDenialObserved)
                assertTrue(saved.rememberedRequest)
                assertFalse(saved.showDepthInStatus)
                assertEquals(39, (depth.preferences.first() as PreferenceRead.Available).preferences.preferredDepth)
                assertNull(app.update(PreferenceUpdate.RememberRequest(enabled = false)))
                assertFalse((app.appPreferences.first() as AppPreferenceRead.Available).value.rememberedRequest)
                assertNull(app.update(PreferenceUpdate.RememberDepth(enabled = false)))
                assertNull(depth.save(DepthPreferences(preferredDepth = 18)))
                assertEquals(65, (depth.preferences.first() as PreferenceRead.Available).preferences.preferredDepth)
            }
        }
    }

    @Test
    fun invalidStoredDepthBlocksAllMutationsWithoutDiscardingOtherValues() {
        runTest {
            val job = SupervisorJob()
            val data = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
                folder.root.resolve("invalid.preferences_pb")
            }
            try {
                data.edit {
                    it[
                        intPreferencesKey("preferred_depth"),
                    ] = 101
                    it[PreferenceKeys.Onboarding] = true
                }
                val app = DataStoreAppPreferences(store = data) {}
                val depth = DataStoreDepthPreferences(store = data) {}
                assertEquals(
                    AppPreferenceRead.Failed(failure = PreferenceFailure.Corruption),
                    app.appPreferences.first(),
                )
                assertEquals(
                    PreferenceFailure.Corruption,
                    app.update(PreferenceUpdate.ShowDepthInStatus(enabled = false)),
                )
                assertEquals(PreferenceFailure.Corruption, depth.save(DepthPreferences(preferredDepth = 65)))
                assertEquals(101, data.data.first()[PreferenceKeys.PreferredDepth])
                assertTrue(data.data.first()[PreferenceKeys.Onboarding] == true)
            } finally {
                job.cancelAndJoin()
            }
        }
    }
}
