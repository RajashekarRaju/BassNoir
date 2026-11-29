package com.developersbreach.bassnoir.production.domain

import androidx.annotation.MainThread
import com.developersbreach.bassnoir.core.datastore.DepthPreferences
import com.developersbreach.bassnoir.core.datastore.DepthPreferencesRepository
import com.developersbreach.bassnoir.core.datastore.PreferenceFailure
import com.developersbreach.bassnoir.core.datastore.PreferenceRead
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

sealed interface PlaybackIntent {
    data object Toggle : PlaybackIntent
    data object Retry : PlaybackIntent
    data class SetRequest(val request: PlaybackRequest) : PlaybackIntent
    data class SetDepth(val depth: Int) : PlaybackIntent
}

private sealed interface PlaybackEvent {
    data class Intent(val value: PlaybackIntent) : PlaybackEvent
    data class Processing(val evidence: ProcessingEvidence) : PlaybackEvent
    data class Route(val route: ExpectedRoute) : PlaybackEvent
}

private fun reduce(state: PlaybackState, event: PlaybackEvent): PlaybackState = when (event) {
    is PlaybackEvent.Processing -> if (state.processing.generation == event.evidence.generation) {
        val evidence = event.evidence
        val retainCleanupFailure = state.processing.failure == PlaybackFailure.ReleaseFailed && !evidence.cleanupConfirmed
        state.copy(processing = if (retainCleanupFailure) evidence.copy(failure = PlaybackFailure.ReleaseFailed) else evidence)
    } else {
        state
    }

    is PlaybackEvent.Route -> state.copy(expectedRoute = event.route)
    is PlaybackEvent.Intent -> when (val intent = event.value) {
        PlaybackIntent.Toggle -> state.changeRequest(
            if (state.request == PlaybackRequest.Dormant) PlaybackRequest.Awakened else PlaybackRequest.Dormant
        )
        is PlaybackIntent.SetRequest -> state.changeRequest(intent.request)
        // No backend can currently certify safe retry eligibility.
        PlaybackIntent.Retry -> state
        is PlaybackIntent.SetDepth -> if (state.processing.depthCapability == DepthCapability.Fixed) {
            state
        } else {
            state.copy(requestedDepth = intent.depth.coerceIn(0, 100))
        }
    }
}

private fun PlaybackState.changeRequest(value: PlaybackRequest): PlaybackState = when {
    request == value -> this
    value == PlaybackRequest.Awakened && requestRecovery != RequestRecovery.CanRequest -> this
    else -> withRequest(value)
}

private fun PlaybackState.withRequest(value: PlaybackRequest) = copy(
    request = value,
    releaseRequested = value == PlaybackRequest.Dormant,
    processing = ProcessingEvidence(
        generation = processing.generation + 1,
        availability = processing.availability,
        depthCapability = processing.depthCapability,
        attachment = if (value == PlaybackRequest.Awakened) Attachment.Checking else Attachment.Unknown,
    ),
)

/** The supplied process scope and all dispatch calls run on the main thread. */
@OptIn(FlowPreview::class)
class PlaybackStore(
    private val backend: PlaybackBackend,
    scope: CoroutineScope,
    preferences: DepthPreferencesRepository? = null,
) {
    private val mutableState = MutableStateFlow(
        PlaybackState().let { state ->
            reduce(
                reduce(state, PlaybackEvent.Processing(backend.processing.value)),
                PlaybackEvent.Route(backend.expectedRoute.value),
            )
        }
    )
    val state = mutableState.asStateFlow()
    private var editedDepth = false
    private val depthWrites = preferences?.let { Channel<Int>(Channel.CONFLATED) }

    init {
        if (preferences != null && depthWrites != null) {
            scope.launch {
                when (val read = preferences.preferences.first()) {
                    is PreferenceRead.Available -> if (!editedDepth) {
                        // Restore the preference without sending a native command.
                        mutableState.value = state.value.copy(requestedDepth = read.preferences.preferredDepth)
                    }
                    is PreferenceRead.Failed -> recordPreferenceFailure(read.failure)
                }
                depthWrites.receiveAsFlow().debounce(120).collect { depth ->
                    if (state.value.preferenceFailure != PreferenceFailure.Corruption) {
                        recordPreferenceFailure(preferences.save(DepthPreferences(depth)))
                    }
                }
            }
        }
        scope.launch {
            backend.processing.collect { apply(PlaybackEvent.Processing(it)) }
        }
        scope.launch {
            backend.expectedRoute.collect { apply(PlaybackEvent.Route(it)) }
        }
    }

    @MainThread
    fun dispatch(intent: PlaybackIntent) {
        val previous = state.value
        val updated = apply(PlaybackEvent.Intent(intent))
        if (intent is PlaybackIntent.SetDepth && updated.requestedDepth != previous.requestedDepth) {
            editedDepth = true
            depthWrites?.trySend(updated.requestedDepth)
        }
        val generation = updated.processing.generation
        when {
            previous.processing.generation != generation -> {
                backend.submit(PlaybackCommand.Request(generation, updated.request, updated.requestedDepth))
            }
            previous.requestedDepth != updated.requestedDepth &&
                updated.request == PlaybackRequest.Awakened &&
                updated.processing.depthCapability != DepthCapability.Fixed -> {
                backend.submit(PlaybackCommand.Depth(generation, updated.requestedDepth))
            }
        }
    }

    private fun recordPreferenceFailure(failure: PreferenceFailure?) {
        mutableState.value = state.value.copy(preferenceFailure = failure)
    }

    private fun apply(event: PlaybackEvent): PlaybackState =
        reduce(mutableState.value, event).also { mutableState.value = it }
}
