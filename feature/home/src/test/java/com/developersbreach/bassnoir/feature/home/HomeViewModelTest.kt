package com.developersbreach.bassnoir.feature.home

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.developersbreach.bassnoir.production.domain.Attachment
import com.developersbreach.bassnoir.production.domain.Availability
import com.developersbreach.bassnoir.production.domain.ExpectedRoute
import com.developersbreach.bassnoir.production.domain.NativeEnabled
import com.developersbreach.bassnoir.production.domain.PlaybackBackend
import com.developersbreach.bassnoir.production.domain.PlaybackCommand
import com.developersbreach.bassnoir.production.domain.PlaybackFailure
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.PlaybackStore
import com.developersbreach.bassnoir.production.domain.ProcessingEvidence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
class HomeViewModelTest {

    @Test
    fun failedPermissionLaunchAllowsExplicitRetryWithoutActivating() {
        runTest {
            Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
            try {
                val backend = RecordingBackend()
                backend.requiresMonitoringPermission = true
                val store = PlaybackStore(backend = backend, scope = backgroundScope)
                val model = HomeViewModel(store = store)
                model.activate(false)
                model.monitoringLaunchFailed()
                runCurrent()
                assertNotNull(model.state.value.failure)
                assertTrue(backend.commands.isEmpty())
                model.activate(false)
                model.monitoringResult(true)
                runCurrent()
                assertEquals(1, backend.commands.size)
            } finally {
                Dispatchers.resetMain()
            }
        }
    }

    @Test
    fun missingMonitoringAccessNeverActivatesAndFalseResultDoesNotClaimDenial() {
        runTest {
            Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
            try {
                val backend = RecordingBackend()
                backend.requiresMonitoringPermission = true
                val store = PlaybackStore(backend = backend, scope = backgroundScope)
                val model = HomeViewModel(store = store)
                model.monitoringSnapshot(false)
                model.activate(false)
                model.activate(false)
                runCurrent()
                assertTrue(backend.commands.isEmpty())
                assertNotNull(model.state.value.monitoringNotice)
                model.monitoringResult(false)
                assertTrue(backend.commands.isEmpty())
                model.activate(false)
                model.monitoringResult(true)
                runCurrent()
                assertEquals(1, backend.commands.size)
                assertEquals(PlaybackRequest.Awakened, store.state.value.request)
            } finally {
                Dispatchers.resetMain()
            }
        }
    }

    @Test
    fun unrequestedPermissionCallbackAfterRecreationCannotActivate() {
        runTest {
            Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
            try {
                val backend = RecordingBackend()
                backend.requiresMonitoringPermission = true
                val store = PlaybackStore(backend = backend, scope = backgroundScope)
                HomeViewModel(store = store).monitoringResult(true)
                assertTrue(backend.commands.isEmpty())
            } finally {
                Dispatchers.resetMain()
            }
        }
    }

    @Test
    fun interruptedCleanupTapVerifiesCleanupWithoutRequestingEnhancement() {
        runTest {
            Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
            try {
                val backend = RecordingBackend()
                backend.supportsCleanupVerification = true
                backend.processing.value = ProcessingEvidence(failure = PlaybackFailure.ReleaseFailed)
                val store = PlaybackStore(backend = backend, scope = backgroundScope)
                val model = HomeViewModel(store = store)
                runCurrent()
                assertTrue(model.state.value.canToggle)
                assertTrue(model.state.value.canVerifyCleanup)
                model.onEvent(HomeEvent.ToggleRequest)
                assertEquals(1, backend.cleanupChecks)
                assertTrue(backend.commands.isEmpty())
                runCurrent()
                assertFalse(model.state.value.canToggle)
                backend.processing.value =
                    ProcessingEvidence(attachment = Attachment.Detached, enabled = NativeEnabled.Disabled)
                runCurrent()
                assertEquals(HeroVisual.Dormant, model.state.value.visual)
                assertFalse(model.state.value.canVerifyCleanup)
            } finally {
                Dispatchers.resetMain()
            }
        }
    }

    @Test
    fun reportsUnavailableAndBlocksAStaleRestartWhileCleanupIsUncertain() {
        runTest {
            Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
            val models = ViewModelStore()
            try {
                val backend = RecordingBackend()
                val store = PlaybackStore(backend = backend, scope = backgroundScope)
                val model = ViewModelProvider.create(
                    models,
                    viewModelFactory {
                        initializer {
                            HomeViewModel(store = store)
                        }
                    },
                )[HomeViewModel::class]

                model.onEvent(HomeEvent.ChangeDepth(percent = 37))
                model.onEvent(HomeEvent.ToggleRequest)
                backend.processing.value = ProcessingEvidence(generation = 1, availability = Availability.Unavailable)
                runCurrent()
                assertEquals(37, model.state.value.depth)
                assertEquals(HeroVisual.Unavailable, model.state.value.visual)

                model.onEvent(HomeEvent.ToggleRequest)
                model.onEvent(HomeEvent.ToggleRequest)
                assertEquals(2, backend.commands.size)
                runCurrent()
                assertEquals(HeroVisual.Releasing, model.state.value.visual)
                assertFalse(model.state.value.canToggle)

                backend.processing.value = ProcessingEvidence(generation = 2, failure = PlaybackFailure.ReleaseFailed)
                runCurrent()
                assertEquals(HeroVisual.Interrupted, model.state.value.visual)
                assertNotNull(model.state.value.failure)
                model.onEvent(HomeEvent.ToggleRequest)
                assertEquals(2, backend.commands.size)

                backend.processing.value = ProcessingEvidence(
                    generation = 2,
                    attachment = Attachment.Detached,
                    enabled = NativeEnabled.Disabled,
                )
                runCurrent()
                assertEquals(HeroVisual.Dormant, model.state.value.visual)
                assertTrue(model.state.value.canToggle)
            } finally {
                models.clear()
                Dispatchers.resetMain()
            }
        }
    }

    private class RecordingBackend : PlaybackBackend {

        override var requiresMonitoringPermission = false

        override var supportsCleanupVerification = false
        var cleanupChecks = 0

        override fun verifyCleanup(
            generation: Long,
        ) {
            cleanupChecks++
        }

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
