package com.developersbreach.bassnoir.production.domain

import com.developersbreach.bassnoir.core.datastore.DepthPreferences
import com.developersbreach.bassnoir.core.datastore.DepthPreferencesRepository
import com.developersbreach.bassnoir.core.datastore.PreferenceFailure
import com.developersbreach.bassnoir.core.datastore.PreferenceRead
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DepthPersistenceTest {
    @Test
    fun restoresOnlyDepthAndCoalescesWritesWithoutSendingNativeCommands() = runTest {
        val backend = NoAudioCommands()
        val repository = Repository()
        val store = PlaybackStore(backend, backgroundScope, repository)
        repository.read.complete(PreferenceRead.Available(DepthPreferences(81)))
        runCurrent()
        assertEquals(81, store.state.value.requestedDepth)
        assertEquals(PlaybackRequest.Dormant, store.state.value.request)
        assertTrue(backend.commands.isEmpty())

        repository.writeFailure = PreferenceFailure.Write
        store.dispatch(PlaybackIntent.SetDepth(10))
        store.dispatch(PlaybackIntent.SetDepth(11))
        advanceTimeBy(121)
        assertEquals(listOf(DepthPreferences(11)), repository.writes)
        assertEquals(11, store.state.value.requestedDepth)
        assertEquals(PreferenceFailure.Write, store.state.value.preferenceFailure)
        repository.writeFailure = null
        store.dispatch(PlaybackIntent.SetDepth(12))
        advanceTimeBy(121)
        assertEquals(null, store.state.value.preferenceFailure)
        assertTrue(backend.commands.isEmpty())
    }

    @Test
    fun aTouchDuringStartupWinsOverSavedDepthAndCorruptionRemainsVisible() = runTest {
        val backend = NoAudioCommands()
        val repository = Repository()
        val store = PlaybackStore(backend, backgroundScope, repository)
        store.dispatch(PlaybackIntent.SetDepth(27))
        repository.read.complete(PreferenceRead.Available(DepthPreferences(81)))
        advanceTimeBy(121)
        assertEquals(27, store.state.value.requestedDepth)
        assertEquals(listOf(DepthPreferences(27)), repository.writes)

        val corruptRepository = Repository()
        val corruptStore = PlaybackStore(backend, backgroundScope, corruptRepository)
        corruptRepository.read.complete(PreferenceRead.Failed(PreferenceFailure.Corruption))
        corruptStore.dispatch(PlaybackIntent.SetDepth(32))
        advanceTimeBy(121)
        assertEquals(PreferenceFailure.Corruption, corruptStore.state.value.preferenceFailure)
        assertEquals(32, corruptStore.state.value.requestedDepth)
        assertTrue(corruptRepository.writes.isEmpty())
        assertTrue(backend.commands.isEmpty())
    }

    private class Repository : DepthPreferencesRepository {
        val read = CompletableDeferred<PreferenceRead>()
        override val preferences = flow { emit(read.await()) }
        val writes = mutableListOf<DepthPreferences>()
        var writeFailure: PreferenceFailure? = null
        override suspend fun save(value: DepthPreferences): PreferenceFailure? {
            writes += value
            return writeFailure
        }
    }

    private class NoAudioCommands : PlaybackBackend {
        override val processing = MutableStateFlow(ProcessingEvidence())
        override val expectedRoute = MutableStateFlow<ExpectedRoute>(ExpectedRoute.Unknown)
        val commands = mutableListOf<PlaybackCommand>()
        override fun submit(command: PlaybackCommand) {
            commands += command
        }
    }
}
