package com.developersbreach.bassnoir.core.datastore

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataStoreDepthPreferencesTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun preferredDepthSurvivesReopeningTheBackingFile() = runTest {
        val file = folder.root.resolve("depth.preferences_pb")
        suspend fun <T> open(body: suspend (DepthPreferencesRepository) -> T): T {
            val job = SupervisorJob()
            val store = PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + job),
            ) { file }
            return try {
                body(DataStoreDepthPreferences(store) { fail("Unexpected storage failure: $it") })
            } finally {
                job.cancelAndJoin()
            }
        }
        open { repository ->
            assertEquals(PreferenceRead.Available(DepthPreferences()), repository.preferences.first())
            assertNull(repository.save(DepthPreferences(83)))
        }
        open { repository ->
            assertEquals(PreferenceRead.Available(DepthPreferences(83)), repository.preferences.first())
        }
    }

    @Test
    fun classifiesReadWriteAndCorruptionAndReportsEachFailureOnce() = runTest {
        val reported = mutableListOf<PreferenceFailure>()
        val io = DataStoreDepthPreferences(failingStore(IOException()), reported::add)
        assertEquals(PreferenceRead.Failed(PreferenceFailure.Read), io.preferences.first())
        assertEquals(PreferenceFailure.Write, io.save(DepthPreferences(48)))
        val corrupt = DataStoreDepthPreferences(failingStore(CorruptionException("fixture")), reported::add)
        assertEquals(PreferenceRead.Failed(PreferenceFailure.Corruption), corrupt.preferences.first())
        assertEquals(PreferenceFailure.Corruption, corrupt.save(DepthPreferences(48)))
        assertEquals(listOf(PreferenceFailure.Read, PreferenceFailure.Write,
            PreferenceFailure.Corruption, PreferenceFailure.Corruption), reported)
    }

    @Test
    fun cancellationIsPropagatedForReadAndWrite() = runTest {
        val cancellation = CancellationException("fixture")
        val repository = DataStoreDepthPreferences(failingStore(cancellation)) { fail("Cancellation was reported") }
        for (read in listOf(true, false)) {
            try {
                if (read) repository.preferences.first() else repository.save(DepthPreferences())
                fail("Cancellation was swallowed")
            } catch (caught: CancellationException) {
                assertSame(cancellation, caught)
            }
        }
    }

    private fun failingStore(error: Exception) = object : DataStore<Preferences> {
        override val data = flow<Preferences> { throw error }
        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences = throw error
    }
}
