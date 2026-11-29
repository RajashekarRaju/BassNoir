package com.developersbreach.bassnoir.production.domain

import androidx.annotation.MainThread
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal sealed interface PlaybackIntent {
    data object Toggle : PlaybackIntent
    data object Retry : PlaybackIntent
    data class SetDepth(val depth: Int) : PlaybackIntent
}

private sealed interface PlaybackEvent {
    data class Intent(val value: PlaybackIntent) : PlaybackEvent
    data class Processing(val evidence: ProcessingEvidence) : PlaybackEvent
    data class Route(val route: ExpectedRoute) : PlaybackEvent
}

private fun reduce(state: PlaybackState, event: PlaybackEvent): PlaybackState = when (event) {
    is PlaybackEvent.Processing -> if (state.processing.generation == event.evidence.generation) {
        state.copy(processing = event.evidence)
    } else {
        state
    }

    is PlaybackEvent.Route -> state.copy(expectedRoute = event.route)
    is PlaybackEvent.Intent -> when (val intent = event.value) {
        PlaybackIntent.Toggle -> state.withRequest(
            if (state.request == PlaybackRequest.Dormant) PlaybackRequest.Awakened else PlaybackRequest.Dormant
        )
        PlaybackIntent.Retry -> if (state.request == PlaybackRequest.Awakened) {
            state.withRequest(state.request)
        } else {
            state
        }
        is PlaybackIntent.SetDepth -> if (state.processing.depthCapability == DepthCapability.Fixed) {
            state
        } else {
            state.copy(requestedDepth = intent.depth.coerceIn(0, 100))
        }
    }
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
internal class PlaybackStore(
    private val backend: PlaybackBackend,
    scope: CoroutineScope,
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

    init {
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

    private fun apply(event: PlaybackEvent): PlaybackState =
        reduce(mutableState.value, event).also { mutableState.value = it }
}
