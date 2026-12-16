package com.developersbreach.bassnoir.production.domain

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlaybackStoreTest {

    @Test
    fun neutralAttachmentAwaitingHeadroomIsWaitingAndCanBeCanceled() {
        val evidence = ProcessingEvidence(
            availability = Availability.Available,
            attachment = Attachment.Attached,
            enabled = NativeEnabled.Enabled,
            control = NativeControl.Held,
            actualDepth = 0,
            failure = PlaybackFailure.HeadroomUnavailable,
        )
        val waiting = PlaybackState(request = PlaybackRequest.Awakened, processing = evidence, requestedDepth = 40)
        assertEquals(PlaybackStatus.Waiting, waiting.status)
        assertEquals(RequestRecovery.CanCancel, waiting.requestRecovery)
        assertEquals(PlaybackStatus.Releasing, waiting.copy(request = PlaybackRequest.Dormant).status)
        assertEquals(
            PlaybackStatus.Awakened,
            waiting.copy(processing = evidence.copy(actualDepth = 40, failure = null)).status,
        )
    }

    @Test
    fun explicitCleanupVerificationCannotAttachOrFabricateDormantAndRejectsDuplicateChecks() {
        runTest {
            val backend = TestBackend(supportsCleanupVerification = true)
            backend.processing.value = ProcessingEvidence(failure = PlaybackFailure.ReleaseFailed)
            val store = PlaybackStore(backend = backend, scope = backgroundScope)
            runCurrent()
            assertTrue(store.state.value.canVerifyCleanup)
            store.dispatch(PlaybackIntent.Toggle)
            assertTrue(backend.commands.isEmpty())
            store.dispatch(PlaybackIntent.VerifyCleanup)
            store.dispatch(PlaybackIntent.VerifyCleanup)
            assertEquals(listOf(0L), backend.cleanupChecks)
            assertEquals(PlaybackRequest.Dormant, store.state.value.request)
            assertEquals(PlaybackStatus.Interrupted, store.state.value.status)
            assertTrue(backend.commands.isEmpty())
            backend.processing.value =
                ProcessingEvidence(failure = PlaybackFailure.ReleaseFailed, availability = Availability.Unavailable)
            runCurrent()
            assertTrue(store.state.value.canVerifyCleanup)
            store.dispatch(PlaybackIntent.VerifyCleanup)
            assertEquals(listOf(0L, 0L), backend.cleanupChecks)
            backend.processing.value =
                ProcessingEvidence(attachment = Attachment.Detached, enabled = NativeEnabled.Disabled)
            runCurrent()
            assertEquals(PlaybackStatus.Dormant, store.state.value.status)
            assertNull(store.state.value.processing.failure)
            store.dispatch(PlaybackIntent.VerifyCleanup)
            assertEquals(2, backend.cleanupChecks.size)
        }
    }

    @Test
    fun unsupportedBackendCannotReceiveCleanupVerification() {
        runTest {
            val backend = TestBackend()
            backend.processing.value = ProcessingEvidence(failure = PlaybackFailure.ReleaseFailed)
            val store = PlaybackStore(backend = backend, scope = backgroundScope)
            store.dispatch(PlaybackIntent.VerifyCleanup)
            assertTrue(backend.cleanupChecks.isEmpty())
            assertEquals(PlaybackStatus.Interrupted, store.state.value.status)
        }
    }

    @Test
    fun externalCancelCannotAffectANewerGenerationOrActivateDormantPlayback() {
        runTest {
            val backend = TestBackend()
            val store = PlaybackStore(backend = backend, scope = backgroundScope)
            store.dispatch(PlaybackIntent.CancelRequest(generation = 0))
            assertTrue(backend.commands.isEmpty())
            store.dispatch(PlaybackIntent.Toggle)
            val first = backend.lastRequest.generation
            store.dispatch(PlaybackIntent.CancelRequest(generation = first - 1))
            assertEquals(PlaybackRequest.Awakened, store.state.value.request)
            store.dispatch(PlaybackIntent.CancelRequest(generation = first))
            val cleanup = backend.lastRequest
            assertEquals(PlaybackRequest.Dormant, cleanup.request)
            assertEquals(PlaybackStatus.Releasing, store.state.value.status)
            store.dispatch(PlaybackIntent.CancelRequest(generation = cleanup.generation))
            assertEquals(cleanup, backend.lastRequest)
            backend.processing.value = ProcessingEvidence(
                generation = cleanup.generation,
                attachment = Attachment.Detached,
                enabled = NativeEnabled.Disabled,
            )
            runCurrent()
            store.dispatch(PlaybackIntent.Toggle)
            val next = backend.lastRequest
            store.dispatch(PlaybackIntent.CancelRequest(generation = first))
            assertEquals(next, backend.lastRequest)
            assertEquals(PlaybackRequest.Awakened, store.state.value.request)
        }
    }

    @Test
    fun awakenedRequiresAllFourNativeObservations() {
        runTest {
            val backend = TestBackend()
            val store = PlaybackStore(backend = backend, scope = backgroundScope)
            store.dispatch(PlaybackIntent.Toggle)
            assertEquals(PlaybackStatus.Awakening, store.state.value.status)

            val active = activeEvidence(generation = backend.lastRequest.generation)
            for (incomplete in listOf(
                active.copy(availability = Availability.Unknown),
                active.copy(attachment = Attachment.Detached),
                active.copy(control = NativeControl.Unknown),
                active.copy(enabled = NativeEnabled.Disabled),
            )) {
                backend.processing.value = incomplete
                runCurrent()
                assertEquals(PlaybackStatus.Waiting, store.state.value.status)
            }
            backend.processing.value = active
            runCurrent()
            assertEquals(PlaybackStatus.Awakened, store.state.value.status)

            backend.processing.value = active.copy(control = NativeControl.Lost)
            runCurrent()
            assertEquals(PlaybackStatus.Interrupted, store.state.value.status)
        }
    }

    @Test
    fun disableAndRetryRejectSupersededReportsAndAcceptCurrentCleanupFailure() {
        runTest {
            val backend = TestBackend()
            val store = PlaybackStore(backend = backend, scope = backgroundScope)
            store.dispatch(PlaybackIntent.Toggle)
            val first = activeEvidence(generation = backend.lastRequest.generation)
            store.dispatch(PlaybackIntent.Toggle)
            val disable = backend.lastRequest
            assertEquals(PlaybackRequest.Dormant, disable.request)
            backend.processing.value = first
            runCurrent()
            assertEquals(PlaybackStatus.Releasing, store.state.value.status)
            assertEquals(NativeEnabled.Unknown, store.state.value.processing.enabled)

            backend.processing.value =
                ProcessingEvidence(generation = disable.generation, failure = PlaybackFailure.ReleaseFailed)
            runCurrent()
            assertEquals(PlaybackFailure.ReleaseFailed, store.state.value.processing.failure)
            assertEquals(PlaybackStatus.Interrupted, store.state.value.status)
            assertEquals(PlaybackRequest.Dormant, store.state.value.request)
            store.dispatch(PlaybackIntent.Toggle)
            store.dispatch(PlaybackIntent.SetRequest(request = PlaybackRequest.Awakened))
            store.dispatch(PlaybackIntent.Retry)
            assertEquals(disable, backend.lastRequest)
            assertEquals(PlaybackStatus.Interrupted, store.state.value.status)
            backend.processing.value = ProcessingEvidence(generation = disable.generation)
            runCurrent()
            assertEquals(PlaybackFailure.ReleaseFailed, store.state.value.processing.failure)
            assertEquals(RequestRecovery.CleanupFailed, store.state.value.requestRecovery)

            backend.processing.value = ProcessingEvidence(
                generation = disable.generation,
                attachment = Attachment.Detached,
                enabled = NativeEnabled.Disabled,
            )
            runCurrent()
            store.dispatch(PlaybackIntent.Toggle)
            val attempt = backend.lastRequest
            store.dispatch(PlaybackIntent.Retry)
            assertEquals(attempt, backend.lastRequest)
            backend.processing.value = activeEvidence(generation = first.generation)
            runCurrent()
            assertEquals(PlaybackStatus.Awakening, store.state.value.status)
            backend.processing.value = activeEvidence(generation = attempt.generation)
            runCurrent()
            assertEquals(PlaybackStatus.Awakened, store.state.value.status)
        }
    }

    @Test
    fun dormantAfterDisableRequiresDetachedAndDisabledEvidence() {
        runTest {
            val backend = TestBackend()
            val store = PlaybackStore(backend = backend, scope = backgroundScope)
            store.dispatch(PlaybackIntent.Toggle)
            store.dispatch(PlaybackIntent.Toggle)
            val generation = backend.lastRequest.generation
            val detached = ProcessingEvidence(generation = generation, attachment = Attachment.Detached)
            backend.processing.value = detached
            runCurrent()
            assertEquals(PlaybackStatus.Releasing, store.state.value.status)

            backend.processing.value =
                detached.copy(enabled = NativeEnabled.Disabled, failure = PlaybackFailure.ReleaseFailed)
            runCurrent()
            assertEquals(PlaybackStatus.Interrupted, store.state.value.status)

            backend.processing.value = detached.copy(enabled = NativeEnabled.Disabled)
            runCurrent()
            assertEquals(PlaybackStatus.Dormant, store.state.value.status)

            backend.processing.value = detached.copy(enabled = NativeEnabled.Enabled)
            runCurrent()
            assertEquals(PlaybackStatus.Releasing, store.state.value.status)
        }
    }

    @Test
    fun routeAndDepthStayIndependentAndFixedStrengthRetainsPreference() {
        runTest {
            val backend = TestBackend()
            val store = PlaybackStore(backend = backend, scope = backgroundScope)
            store.dispatch(PlaybackIntent.SetDepth(depth = -5))
            assertEquals(0, store.state.value.requestedDepth)
            assertTrue(backend.commands.isEmpty())
            store.dispatch(PlaybackIntent.Toggle)
            val generation = backend.lastRequest.generation
            assertEquals(0, backend.lastRequest.depth)
            store.dispatch(PlaybackIntent.SetDepth(depth = 30))
            assertEquals(PlaybackCommand.Depth(generation = generation, depth = 30), backend.commands.last())
            assertNull(store.state.value.processing.actualDepth)

            backend.expectedRoute.value = ExpectedRoute.Multiple
            backend.processing.value = activeEvidence(
                generation = generation,
            ).copy(depthCapability = DepthCapability.Fixed, actualDepth = null)
            runCurrent()
            val commandCount = backend.commands.size
            store.dispatch(PlaybackIntent.SetDepth(depth = 90))
            assertEquals(commandCount, backend.commands.size)
            assertEquals(30, store.state.value.requestedDepth)
            assertEquals(ExpectedRoute.Multiple, store.state.value.expectedRoute)
            assertEquals(PlaybackStatus.Awakened, store.state.value.status)
        }
    }

    @Test
    fun unsupportedAndAttachFailureStayUnavailable() {
        runTest {
            val backend = TestBackend()
            val store = PlaybackStore(backend = backend, scope = backgroundScope)
            store.dispatch(PlaybackIntent.Toggle)
            val generation = backend.lastRequest.generation
            backend.processing.value =
                ProcessingEvidence(generation = generation, availability = Availability.Unsupported)
            runCurrent()
            assertEquals(PlaybackStatus.Unavailable, store.state.value.status)
            backend.processing.value = ProcessingEvidence(
                generation = generation,
                availability = Availability.Available,
                failure = PlaybackFailure.AttachFailed,
            )
            runCurrent()
            assertEquals(PlaybackStatus.Unavailable, store.state.value.status)
        }
    }

    private fun activeEvidence(
        generation: Long,
    ): ProcessingEvidence {
        return ProcessingEvidence(
            generation = generation,
            availability = Availability.Available,
            attachment = Attachment.Attached,
            control = NativeControl.Held,
            enabled = NativeEnabled.Enabled,
            depthCapability = DepthCapability.Adjustable,
            actualDepth = 65,
        )
    }

    private class TestBackend(
        override val supportsCleanupVerification: Boolean = false,
    ) : PlaybackBackend {

        val cleanupChecks = mutableListOf<Long>()

        override fun verifyCleanup(
            generation: Long,
        ) {
            cleanupChecks += generation
        }

        override val processing = MutableStateFlow(ProcessingEvidence())
        override val expectedRoute = MutableStateFlow<ExpectedRoute>(ExpectedRoute.Unknown)
        val commands = mutableListOf<PlaybackCommand>()
        val lastRequest get() = commands.last() as PlaybackCommand.Request

        override fun submit(
            command: PlaybackCommand,
        ) {
            commands += command
        }
    }
}
