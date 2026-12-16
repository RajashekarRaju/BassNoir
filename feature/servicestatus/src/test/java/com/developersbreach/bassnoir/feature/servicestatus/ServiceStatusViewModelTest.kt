package com.developersbreach.bassnoir.feature.servicestatus

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.developersbreach.bassnoir.core.ui.UiText
import com.developersbreach.bassnoir.core.ui.message
import com.developersbreach.bassnoir.production.domain.Availability
import com.developersbreach.bassnoir.production.domain.ExpectedRoute
import com.developersbreach.bassnoir.production.domain.PlaybackBackend
import com.developersbreach.bassnoir.production.domain.PlaybackCommand
import com.developersbreach.bassnoir.production.domain.PlaybackFailure
import com.developersbreach.bassnoir.production.domain.PlaybackIntent
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.PlaybackState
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ServiceStatusViewModelTest {

    @Test
    fun recoveryExplanationReflectsBackendCapabilityWithoutChangingEligibility() {
        for (availability in Availability.entries) {
            val state = PlaybackState(processing = ProcessingEvidence(availability = availability))
            val supported = availability == Availability.Available
            assertEquals(
                UiText.Resource(
                    id = if (supported) {
                        R.string.status_recovery_request_supported
                    } else {
                        R.string.status_recovery_request
                    },
                ),
                state.toServiceStatus().recovery,
            )
            val active = state.copy(request = PlaybackRequest.Awakened).toServiceStatus()
            assertEquals(
                UiText.Resource(
                    id = if (supported) R.string.status_recovery_cancel_supported else R.string.status_recovery_cancel,
                ),
                active.recovery,
            )
            assertTrue(active.canDisable)
        }
    }

    @Test
    fun mapsEveryFailureAndKeepsRequestedAndAppliedDepthSeparate() {
        for (failure in PlaybackFailure.entries) {
            val state = PlaybackState(
                request = PlaybackRequest.Awakened,
                requestedDepth = 75,
                processing = ProcessingEvidence(actualDepth = 40, failure = failure),
            ).toServiceStatus()
            assertEquals(failure.message(), state.failure)
            assertEquals(75, state.requestedDepth)
            assertEquals(40, state.appliedDepth)
            assertEquals(failure == PlaybackFailure.DepthWriteFailed, state.showAppliedDepth)
        }
        val unknown = PlaybackState(
            processing = ProcessingEvidence(failure = PlaybackFailure.DepthWriteFailed),
        ).toServiceStatus()
        assertTrue(unknown.showAppliedDepth)
        assertNull(unknown.appliedDepth)
    }

    @Test
    fun duplicateDisableCannotReenableAndCleanupFailurePersists() {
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
                            ServiceStatusViewModel(store = store)
                        }
                    },
                )[ServiceStatusViewModel::class]
                store.dispatch(PlaybackIntent.Toggle)
                runCurrent()
                assertTrue(model.state.value.canDisable)
                model.onEvent(ServiceStatusEvent.DisableRequest)
                model.onEvent(ServiceStatusEvent.DisableRequest)
                backend.processing.value = ProcessingEvidence(generation = 2, failure = PlaybackFailure.ReleaseFailed)
                runCurrent()

                assertEquals(listOf(PlaybackRequest.Awakened, PlaybackRequest.Dormant), backend.requests)
                assertFalse(model.state.value.canDisable)
                assertEquals(PlaybackFailure.ReleaseFailed.message(), model.state.value.failure)
            } finally {
                models.clear()
                Dispatchers.resetMain()
            }
        }
    }

    private class RecordingBackend : PlaybackBackend {

        override val processing = MutableStateFlow(ProcessingEvidence())
        override val expectedRoute = MutableStateFlow<ExpectedRoute>(ExpectedRoute.Unknown)
        val requests = mutableListOf<PlaybackRequest>()

        override fun submit(
            command: PlaybackCommand,
        ) {
            if (command is PlaybackCommand.Request) requests += command.request
        }
    }
}
