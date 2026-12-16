package com.developersbreach.bassnoir.production.domain

import androidx.annotation.MainThread
import com.developersbreach.bassnoir.core.datastore.AppPreferencesRepository
import com.developersbreach.bassnoir.core.datastore.DepthPreferences
import com.developersbreach.bassnoir.core.datastore.DepthPreferencesRepository
import com.developersbreach.bassnoir.core.datastore.PreferenceFailure
import com.developersbreach.bassnoir.core.datastore.PreferenceRead
import com.developersbreach.bassnoir.core.datastore.PreferenceUpdate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

sealed interface PlaybackIntent {
    data object VerifyCleanup : PlaybackIntent

    data object Toggle : PlaybackIntent

    data object Retry : PlaybackIntent

    data object RetryPreferences : PlaybackIntent

    data object FinishDepth : PlaybackIntent

    data class CancelRequest(
        val generation: Long,
    ) : PlaybackIntent

    data class SetRequest(
        val request: PlaybackRequest,
    ) : PlaybackIntent

    data class SetDepth(
        val depth: Int,
    ) : PlaybackIntent
}

private sealed interface PlaybackEvent {
    data class Intent(
        val value: PlaybackIntent,
    ) : PlaybackEvent

    data class Processing(
        val evidence: ProcessingEvidence,
    ) : PlaybackEvent

    data class Route(
        val route: ExpectedRoute,
    ) : PlaybackEvent
}

private fun reduce(
    state: PlaybackState,
    event: PlaybackEvent,
): PlaybackState {
    return when (event) {
        is PlaybackEvent.Processing -> {
            if (state.processing.generation == event.evidence.generation) {
                val evidence = event.evidence
                val retainCleanupFailure =
                    state.processing.failure == PlaybackFailure.ReleaseFailed && !evidence.cleanupConfirmed
                state.copy(
                    processing = if (retainCleanupFailure) {
                        evidence.copy(failure = PlaybackFailure.ReleaseFailed)
                    } else {
                        evidence
                    },
                )
            } else {
                state
            }
        }

        is PlaybackEvent.Route -> {
            state.copy(expectedRoute = event.route)
        }

        is PlaybackEvent.Intent -> {
            when (val intent = event.value) {
                PlaybackIntent.Toggle -> {
                    state.changeRequest(
                        if (state.request == PlaybackRequest.Dormant) {
                            PlaybackRequest.Awakened
                        } else {
                            PlaybackRequest.Dormant
                        },
                    )
                }

                is PlaybackIntent.CancelRequest -> {
                    if (intent.generation == state.processing.generation &&
                        state.requestRecovery == RequestRecovery.CanCancel
                    ) {
                        state.changeRequest(PlaybackRequest.Dormant)
                    } else {
                        state
                    }
                }

                is PlaybackIntent.SetRequest -> {
                    state.changeRequest(intent.request)
                }

                // No backend can currently certify safe retry eligibility.
                PlaybackIntent.Retry, PlaybackIntent.RetryPreferences, PlaybackIntent.FinishDepth,
                PlaybackIntent.VerifyCleanup,
                -> {
                    state
                }

                is PlaybackIntent.SetDepth -> {
                    if (state.processing.depthCapability == DepthCapability.Fixed) {
                        state
                    } else {
                        state.copy(requestedDepth = intent.depth.coerceIn(0, 100))
                    }
                }
            }
        }
    }
}

private fun PlaybackState.changeRequest(
    value: PlaybackRequest,
): PlaybackState {
    return when {
        request == value -> this
        value == PlaybackRequest.Awakened && requestRecovery != RequestRecovery.CanRequest -> this
        else -> withRequest(value)
    }
}

private fun PlaybackState.withRequest(
    value: PlaybackRequest,
): PlaybackState {
    return copy(
        request = value,
        releaseRequested = value == PlaybackRequest.Dormant,
        processing = ProcessingEvidence(
            generation = processing.generation + 1,
            availability = processing.availability,
            depthCapability = processing.depthCapability,
            attachment = if (value == PlaybackRequest.Awakened) Attachment.Checking else Attachment.Unknown,
        ),
    )
}

/** The supplied process scope and all dispatch calls run on the main thread. */
@OptIn(FlowPreview::class)
class PlaybackStore(
    private val backend: PlaybackBackend,
    private val scope: CoroutineScope,
    private val preferences: DepthPreferencesRepository? = null,
    private val appPreferences: AppPreferencesRepository? = null,
) {

    private val mutableState = MutableStateFlow(
        PlaybackState(
            cleanupVerificationSupported = backend.supportsCleanupVerification,
            monitoringPermissionRequired = backend.requiresMonitoringPermission,
            preferenceInitialization = if (preferences == null) {
                PreferenceInitialization.Ready
            } else {
                PreferenceInitialization.Loading
            },
        ).let { state ->
            reduce(
                state = reduce(state = state, event = PlaybackEvent.Processing(evidence = backend.processing.value)),
                event = PlaybackEvent.Route(route = backend.expectedRoute.value),
            )
        },
    )
    val state = mutableState.asStateFlow()
    private val requestWrites = Channel<Boolean>(Channel.CONFLATED)
    private var editedDepth = false
    private var preferencesReady = preferences == null
    private var readJob: Job? = null
    private var preferenceReadFailed = false

    private data class DepthWrite(
        val depth: Int,
        val final: Boolean,
    )

    private val depthWrites = preferences?.let {
        Channel<DepthWrite>(Channel.CONFLATED)
    }

    init {
        if (appPreferences != null) {
            scope.launch {
                for (requested in requestWrites) {
                    val failure = appPreferences.update(
                        PreferenceUpdate
                            .RememberedRequest(requested = requested),
                    )
                    mutableState.value = state.value.copy(requestPreferenceFailure = failure)
                }
            }
        }
        if (preferences != null && depthWrites != null) {
            restorePreferences()
            scope.launch {
                depthWrites.receiveAsFlow().debounce { if (it.final) 0L else 120L }.collect { write ->
                    if (preferencesReady && !preferenceReadFailed &&
                        state.value.preferenceFailure != PreferenceFailure.Corruption
                    ) {
                        val failure = preferences.save(DepthPreferences(preferredDepth = write.depth))
                        if (!preferenceReadFailed) {
                            recordPreferenceFailure(failure = failure)
                        }
                    }
                }
            }
        }
        scope.launch {
            backend.processing.collect {
                apply(event = PlaybackEvent.Processing(evidence = it))
            }
        }
        scope.launch {
            backend.expectedRoute.collect {
                apply(event = PlaybackEvent.Route(route = it))
            }
        }
    }

    @MainThread
    fun dispatch(
        intent: PlaybackIntent,
    ) {
        if (intent == PlaybackIntent.VerifyCleanup) {
            if (state.value.canVerifyCleanup) {
                mutableState.value = state.value.copy(
                    processing = state.value.processing.copy(attachment = Attachment.Checking),
                )
                backend.verifyCleanup(state.value.processing.generation)
            }
            return
        }
        if (intent == PlaybackIntent.RetryPreferences) {
            if ((!preferencesReady || preferenceReadFailed) &&
                state.value.preferenceFailure?.canRetryStorage != false
            ) {
                restorePreferences()
            } else if (preferencesReady && state.value.preferenceFailure?.canRetryStorage == true) {
                depthWrites?.trySend(DepthWrite(state.value.requestedDepth, true))
            }
            if (state.value.requestPreferenceFailure?.canRetryStorage == true) {
                requestWrites.trySend(state.value.request == PlaybackRequest.Awakened)
            }
            return
        }
        if (intent == PlaybackIntent.FinishDepth) {
            if (editedDepth) {
                depthWrites?.trySend(DepthWrite(state.value.requestedDepth, true))
            }
            return
        }
        if (!preferencesReady && (intent == PlaybackIntent.Toggle || intent is PlaybackIntent.SetRequest)) {
            val pending = when (intent) {
                PlaybackIntent.Toggle -> {
                    if ((state.value.pendingRequest ?: state.value.request) == PlaybackRequest.Dormant) {
                        PlaybackRequest.Awakened
                    } else {
                        PlaybackRequest.Dormant
                    }
                }

                is PlaybackIntent.SetRequest -> {
                    intent.request
                }

                else -> {
                    error("Request intent expected")
                }
            }
            mutableState.value = state.value.copy(pendingRequest = pending)
            return
        }
        val previous = state.value
        val updated = apply(event = PlaybackEvent.Intent(value = intent))
        if (intent is PlaybackIntent.SetDepth && previous.processing.depthCapability != DepthCapability.Fixed) {
            editedDepth = true
            depthWrites?.trySend(DepthWrite(updated.requestedDepth, false))
        }
        val generation = updated.processing.generation
        when {
            previous.processing.generation != generation -> {
                requestWrites.trySend(updated.request == PlaybackRequest.Awakened)
                backend.submit(
                    PlaybackCommand.Request(
                        generation = generation,
                        request = updated.request,
                        depth = updated.requestedDepth,
                    ),
                )
            }

            previous.requestedDepth != updated.requestedDepth &&
                updated.request == PlaybackRequest.Awakened &&
                updated.processing.depthCapability != DepthCapability.Fixed -> {
                backend.submit(PlaybackCommand.Depth(generation = generation, depth = updated.requestedDepth))
            }
        }
    }

    private fun restorePreferences() {
        val repository = preferences ?: return
        if (readJob?.isActive == true) return
        mutableState.value = state.value.copy(preferenceInitialization = PreferenceInitialization.Loading)
        readJob = scope.launch {
            repository.preferences.firstOrNull { read ->
                applyPreferenceRead(read = read)
                read is PreferenceRead.Failed
            }
        }
    }

    private fun applyPreferenceRead(
        read: PreferenceRead,
    ) {
        when (read) {
            is PreferenceRead.Available -> {
                if (preferencesReady && !preferenceReadFailed) return
                preferenceReadFailed = false
                if (!editedDepth) {
                    mutableState.value = state.value.copy(requestedDepth = read.preferences.preferredDepth)
                }
                preferencesReady = true
                recordPreferenceFailure(failure = null)
                if (editedDepth) {
                    depthWrites?.trySend(DepthWrite(state.value.requestedDepth, true))
                }
                val request = state.value.pendingRequest
                mutableState.value = state.value.copy(
                    preferenceInitialization = PreferenceInitialization.Ready,
                    pendingRequest = null,
                )
                if (request != null) {
                    dispatch(intent = PlaybackIntent.SetRequest(request = request))
                }
            }

            is PreferenceRead.Failed -> {
                preferenceReadFailed = true
                mutableState.value = state.value.copy(
                    preferenceInitialization = PreferenceInitialization.Failed,
                )
                recordPreferenceFailure(failure = read.failure)
            }
        }
    }

    private fun recordPreferenceFailure(
        failure: PreferenceFailure?,
    ) {
        mutableState.value = state.value.copy(preferenceFailure = failure)
    }

    private fun apply(
        event: PlaybackEvent,
    ): PlaybackState {
        return reduce(state = mutableState.value, event = event).also { mutableState.value = it }
    }
}
