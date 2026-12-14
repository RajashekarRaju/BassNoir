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
    fun restoresOnlyDepthAndCoalescesWritesWithoutSendingNativeCommands() {
        runTest {
            val backend = NoAudioCommands()
            val repository = Repository()
            val store = PlaybackStore(backend = backend, scope = backgroundScope, preferences = repository)
            repository.read.complete(PreferenceRead.Available(preferences = DepthPreferences(preferredDepth = 81)))
            runCurrent()
            assertEquals(81, store.state.value.requestedDepth)
            assertEquals(PlaybackRequest.Dormant, store.state.value.request)
            assertTrue(backend.commands.isEmpty())

            repository.writeFailure = PreferenceFailure.Write
            store.dispatch(PlaybackIntent.SetDepth(depth = 10))
            store.dispatch(PlaybackIntent.SetDepth(depth = 11))
            advanceTimeBy(121)
            assertEquals(listOf(DepthPreferences(preferredDepth = 11)), repository.writes)
            assertEquals(11, store.state.value.requestedDepth)
            assertEquals(PreferenceFailure.Write, store.state.value.preferenceFailure)
            repository.writeFailure = null
            store.dispatch(PlaybackIntent.SetDepth(depth = 12))
            advanceTimeBy(121)
            assertEquals(null, store.state.value.preferenceFailure)
            assertTrue(backend.commands.isEmpty())
        }
    }

    @Test
    fun aTouchDuringStartupWinsOverSavedDepthAndCorruptionRemainsVisible() {
        runTest {
            val backend = NoAudioCommands()
            val repository = Repository()
            val store = PlaybackStore(backend = backend, scope = backgroundScope, preferences = repository)
            store.dispatch(PlaybackIntent.SetDepth(depth = 27))
            repository.read.complete(PreferenceRead.Available(preferences = DepthPreferences(preferredDepth = 81)))
            advanceTimeBy(121)
            assertEquals(27, store.state.value.requestedDepth)
            assertEquals(listOf(DepthPreferences(preferredDepth = 27)), repository.writes)

            val corruptRepository = Repository()
            val corruptStore = PlaybackStore(
                backend = backend,
                scope = backgroundScope,
                preferences = corruptRepository,
            )
            corruptRepository.read.complete(PreferenceRead.Failed(failure = PreferenceFailure.Corruption))
            corruptStore.dispatch(PlaybackIntent.SetDepth(depth = 32))
            advanceTimeBy(121)
            assertEquals(PreferenceFailure.Corruption, corruptStore.state.value.preferenceFailure)
            assertEquals(32, corruptStore.state.value.requestedDepth)
            assertTrue(corruptRepository.writes.isEmpty())
            assertTrue(backend.commands.isEmpty())
        }
    }

    @Test
    fun explicitTemporaryDefaultWinsAndFinalGestureFlushesImmediately() {
        runTest {
            val repository = Repository()
            val backend = NoAudioCommands()
            val store = PlaybackStore(backend = backend, scope = backgroundScope, preferences = repository)
            store.dispatch(PlaybackIntent.SetDepth(depth = 65))
            store.dispatch(PlaybackIntent.FinishDepth)
            repository.read.complete(PreferenceRead.Available(preferences = DepthPreferences(preferredDepth = 81)))
            runCurrent()
            assertEquals(65, store.state.value.requestedDepth)
            assertEquals(listOf(DepthPreferences(preferredDepth = 65)), repository.writes)
            store.dispatch(PlaybackIntent.SetDepth(depth = 43))
            store.dispatch(PlaybackIntent.FinishDepth)
            runCurrent()
            assertEquals(
                listOf(DepthPreferences(preferredDepth = 65), DepthPreferences(preferredDepth = 43)),
                repository.writes,
            )
            assertTrue(backend.commands.isEmpty())
        }
    }

    @Test
    fun requestWaitsForRestoredDepthAndPendingCancellationIsCoalesced() {
        runTest {
            val repository = Repository()
            val backend = NoAudioCommands()
            val store = PlaybackStore(backend = backend, scope = backgroundScope, preferences = repository)
            store.dispatch(PlaybackIntent.Toggle)
            assertTrue(backend.commands.isEmpty())
            repository.read.complete(PreferenceRead.Available(preferences = DepthPreferences(preferredDepth = 81)))
            runCurrent()
            assertEquals(
                listOf(PlaybackCommand.Request(generation = 1, request = PlaybackRequest.Awakened, depth = 81)),
                backend.commands,
            )

            val cancelledRepository = Repository()
            val cancelledBackend = NoAudioCommands()
            val cancelledStore = PlaybackStore(
                backend = cancelledBackend,
                scope = backgroundScope,
                preferences = cancelledRepository,
            )
            cancelledStore.dispatch(PlaybackIntent.Toggle)
            cancelledStore.dispatch(PlaybackIntent.Toggle)
            cancelledRepository.read.complete(
                PreferenceRead.Available(preferences = DepthPreferences(preferredDepth = 81)),
            )
            runCurrent()
            assertTrue(cancelledBackend.commands.isEmpty())
        }
    }

    @Test
    fun failedReadRetainsEditsAndRequestUntilExplicitSuccessfulReread() {
        runTest {
            var read: PreferenceRead = PreferenceRead.Failed(failure = PreferenceFailure.Read)
            val writes = mutableListOf<DepthPreferences>()
            val repository = object : DepthPreferencesRepository {

                override val preferences = flow {
                    emit(read)
                }

                override suspend fun save(
                    value: DepthPreferences,
                ): PreferenceFailure? {
                    writes += value
                    return null
                }
            }
            val backend = NoAudioCommands()
            val store = PlaybackStore(backend = backend, scope = backgroundScope, preferences = repository)
            store.dispatch(PlaybackIntent.Toggle)
            runCurrent()
            store.dispatch(PlaybackIntent.SetDepth(depth = 65))
            store.dispatch(PlaybackIntent.FinishDepth)
            runCurrent()
            assertEquals(PreferenceFailure.Read, store.state.value.preferenceFailure)
            assertEquals(PreferenceInitialization.Failed, store.state.value.preferenceInitialization)
            assertTrue(backend.commands.isEmpty())
            assertTrue(writes.isEmpty())
            read = PreferenceRead.Available(preferences = DepthPreferences(preferredDepth = 81))
            store.dispatch(PlaybackIntent.RetryPreferences)
            runCurrent()
            assertEquals(65, store.state.value.requestedDepth)
            assertEquals(listOf(DepthPreferences(preferredDepth = 65)), writes)
            assertEquals(
                listOf(PlaybackCommand.Request(generation = 1, request = PlaybackRequest.Awakened, depth = 65)),
                backend.commands,
            )
            assertEquals(null, store.state.value.preferenceFailure)
        }
    }

    @Test
    fun readFailureAfterStartupBlocksPersistenceUntilReread() {
        runTest {
            val values = MutableStateFlow<PreferenceRead>(
                PreferenceRead.Available(preferences = DepthPreferences(preferredDepth = 81)),
            )
            val writes = mutableListOf<DepthPreferences>()
            val repository = object : DepthPreferencesRepository {

                override val preferences = values

                override suspend fun save(
                    value: DepthPreferences,
                ): PreferenceFailure? {
                    writes.add(value)
                    return null
                }
            }
            val backend = NoAudioCommands()
            val store = PlaybackStore(backend = backend, scope = backgroundScope, preferences = repository)
            runCurrent()
            assertEquals(81, store.state.value.requestedDepth)
            values.value = PreferenceRead.Failed(failure = PreferenceFailure.Read)
            runCurrent()
            store.dispatch(PlaybackIntent.SetDepth(depth = 45))
            store.dispatch(PlaybackIntent.FinishDepth)
            runCurrent()
            assertEquals(PreferenceFailure.Read, store.state.value.preferenceFailure)
            assertTrue(writes.isEmpty())
            assertTrue(backend.commands.isEmpty())
            values.value = PreferenceRead.Available(preferences = DepthPreferences(preferredDepth = 81))
            store.dispatch(PlaybackIntent.RetryPreferences)
            runCurrent()
            assertEquals(45, store.state.value.requestedDepth)
            assertEquals(listOf(DepthPreferences(preferredDepth = 45)), writes)
            assertEquals(null, store.state.value.preferenceFailure)
        }
    }

    private class Repository : DepthPreferencesRepository {

        val read = CompletableDeferred<PreferenceRead>()
        override val preferences = flow {
            emit(read.await())
        }
        val writes = mutableListOf<DepthPreferences>()
        var writeFailure: PreferenceFailure? = null

        override suspend fun save(
            value: DepthPreferences,
        ): PreferenceFailure? {
            writes += value
            return writeFailure
        }
    }

    private class NoAudioCommands : PlaybackBackend {

        override val processing = MutableStateFlow(ProcessingEvidence())
        override val expectedRoute = MutableStateFlow<ExpectedRoute>(ExpectedRoute.Unknown)
        val commands = mutableListOf<PlaybackCommand>()

        override fun submit(
            command: PlaybackCommand,
        ) {
            commands += command
        }
    }
}
