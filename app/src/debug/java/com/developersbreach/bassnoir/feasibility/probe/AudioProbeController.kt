package com.developersbreach.bassnoir.feasibility.probe

import androidx.annotation.MainThread
import com.developersbreach.bassnoir.audio.engine.ProbeEffect
import com.developersbreach.bassnoir.audio.engine.ProbeEngine
import com.developersbreach.bassnoir.audio.session.ProbeMode
import com.developersbreach.bassnoir.audio.session.SpectrumTarget
import com.developersbreach.bassnoir.audio.session.supports
import com.developersbreach.bassnoir.feasibility.diagnostics.ProbeDiagnostics
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal interface GlobalVisualizerOrder {
    fun releaseBeforeEffect(
        target: SpectrumTarget,
    )

    fun recreateAfterEffect(
        target: SpectrumTarget,
        effectEnabled: Boolean,
    )
}

internal interface AudioProbeBackend {
    fun playTone(
        amplitude: ToneAmplitude,
    ): ProbeTone

    fun attach(
        engine: ProbeEngine,
        sessionId: Int,
        onChanged: (interrupted: Boolean) -> Unit,
    ): ProbeEffect
}

internal interface ProbeTone : AutoCloseable {
    val sessionId: Int
}

// UI commands and Android effect callbacks are serialized on the main looper.
@MainThread
internal class AudioProbeController(
    private val backend: AudioProbeBackend,
    private val diagnostics: ProbeDiagnostics = ProbeDiagnostics(),
    private val visualizerOrder: GlobalVisualizerOrder? = null,
    val experimentsEnabled: Boolean = diagnostics.enabled,
) {

    private val mutableState = MutableStateFlow(ProbeState())
    val state = mutableState.asStateFlow()

    private var tone: ProbeTone? = null
    private var effect: ProbeEffect? = null
    private var generation = 0L

    init {
        diagnostics.state = { state.value }
    }

    private fun updateState(
        transform: (ProbeState) -> ProbeState,
    ) {
        val before = state.value
        mutableState.update { previous ->
            val next = transform(previous)
            if (previous.depth != next.depth || previous.requested != next.requested ||
                previous.awakened != next.awakened || previous.engine != next.engine
            ) {
                next.copy(measurementRevision = previous.measurementRevision + 1)
            } else {
                next
            }
        }
        val next = state.value
        val session = next.attemptedSessionId ?: before.attemptedSessionId ?: next.selectedSessionId
        if (before.depth != next.depth) {
            diagnostics.event("DEPTH_CHANGE", session) { "previous_depth=${before.depth} new_depth=${next.depth}" }
        }
        if (before.requested != next.requested || before.awakened != next.awakened || before.engine != next.engine) {
            diagnostics.event("STATE_CHANGE", session) {
                "previous_requested=${before.requested} previous_awakened=${before.awakened} " +
                    "previous_engine=${before.engine.name} route=${diagnostics.route()}"
            }
        }
    }

    fun reserveExternalLab(): Boolean {
        val current = state.value
        if (current.externalLabReserved || current.requested || tone != null || diagnostics.auto != null) return false
        mutableState.update {
            it.copy(externalLabReserved = true)
        }
        return true
    }

    fun releaseExternalLab() {
        mutableState.update {
            it.copy(externalLabReserved = false)
        }
    }

    fun selectEngine(
        engine: ProbeEngine,
    ) {
        if (state.value.externalLabReserved) return
        val current = state.value
        if (engine == current.engine) return
        val mode = if (engine.supports(current.mode)) {
            current.mode
        } else {
            ProbeMode.OWNED
        }
        if (current.requested && !clearRequestAndRelease()) return
        val message = if (mode != current.mode) "Select an app-owned or global session for ${engine.label}." else null
        updateState {
            it.copy(engine = engine, mode = mode, message = message)
        }
        // Carry the request across an explicit engine switch only for the same session mode.
        if (current.requested && mode == current.mode) requestEnable()
    }

    fun selectMode(
        mode: ProbeMode,
    ) {
        if (state.value.externalLabReserved) return
        val current = state.value
        if (mode == current.mode || current.requested || !current.engine.supports(mode)) {
            return
        }
        mutableState.update {
            it.copy(message = null)
        }
        stop()
        mutableState.update {
            it.copy(mode = mode)
        }
        diagnostics.event("TEST_CONTEXT") { "action=select_mode previous_mode=${current.mode.name}" }
    }

    fun setExternalSession(
        value: String,
    ) {
        if (state.value.externalLabReserved) return
        if (state.value.requested) return
        mutableState.update {
            it.copy(externalSession = value, message = null)
        }
    }

    fun selectExperiment(
        experiment: DynamicsExperiment,
    ) {
        if (state.value.externalLabReserved) return
        val current = state.value
        if (!experimentsEnabled || !current.comparesOwnedSessionToGlobal || current.requested ||
            tone != null || experiment == current.experiment
        ) {
            return
        }
        mutableState.update {
            it.copy(experiment = experiment, message = null)
        }
        diagnostics.event("TEST_CONTEXT") { "action=select_experiment previous_experiment=${current.experiment.name}" }
    }

    fun toggleTone() {
        if (state.value.externalLabReserved) return
        if (state.value.mode != ProbeMode.OWNED) return
        if (tone != null) {
            stop()
            return
        }
        try {
            val current = state.value
            val amplitude =
                if (current.comparesOwnedSessionToGlobal) current.experiment.amplitude else ToneAmplitude.FULL
            val playing = backend.playTone(amplitude)
            tone = playing
            mutableState.update {
                it.copy(toneSessionId = playing.sessionId, playingAmplitude = amplitude, message = null)
            }
            diagnostics.event("TEST_CONTEXT", playing.sessionId) {
                "action=play_test_tone route=${diagnostics.route()}"
            }
        } catch (error: RuntimeException) {
            report(operation = "Test tone failed", error = error)
        }
    }

    fun requestEnable() {
        if (state.value.externalLabReserved) return
        val current = state.value
        if (current.requested || current.isPcmControl) return
        val sessionId = current.selectedSessionId?.let {
            if (current.comparesOwnedSessionToGlobal && current.experiment != DynamicsExperiment.INDIVIDUAL) {
                0
            } else {
                it
            }
        }
        if (sessionId == null) {
            val message = when (current.mode) {
                ProbeMode.OWNED -> "Play the test tone first."
                else -> "Enter a positive session ID from a cooperating player."
            }
            mutableState.update {
                it.copy(message = message)
            }
            return
        }
        val reversedTarget = current.spectrumTarget.takeIf {
            current.comparesOwnedSessionToGlobal && current.experiment == DynamicsExperiment.REVERSED
        }
        if (current.comparesOwnedSessionToGlobal) {
            diagnostics.event("TEST_CONTEXT", sessionId) {
                "action=initialization_sequence step=effect_request reversed=${reversedTarget != null}"
            }
        }
        if (reversedTarget != null) {
            visualizerOrder?.releaseBeforeEffect(reversedTarget)
        }
        try {
            attachAndEnable(current = current, sessionId = sessionId)
        } finally {
            if (reversedTarget != null) {
                visualizerOrder?.recreateAfterEffect(reversedTarget, state.value.awakened)
            }
        }
    }

    private fun attachAndEnable(
        current: ProbeState,
        sessionId: Int,
    ) {
        val attempt = ++generation
        updateState {
            it.copy(requested = true, attemptedSessionId = sessionId, message = null)
        }
        try {
            val attached = backend.attach(current.engine, sessionId) { interrupted ->
                if (generation == attempt) {
                    refresh(interrupted = interrupted)
                }
            }
            effect = attached
            mutableState.update {
                it.copy(attached = true)
            }
            val reading = attached.read()
            when {
                !reading.controllable -> {
                    mutableState.update {
                        it.copy(message = "Android did not grant control.")
                    }
                }

                current.engine == ProbeEngine.EQUALIZER && !reading.adjustable -> {
                    mutableState.update {
                        it.copy(message = "No usable bass gain range on this session.")
                    }
                }

                else -> {
                    attached.enable(current.depth)
                    updateState {
                        it.copy(enableConfirmed = true)
                    }
                }
            }
        } catch (error: RuntimeException) {
            updateState {
                it.copy(attached = false, reading = null, enableConfirmed = false)
            }
            try {
                releaseEffect()
            } catch (cleanup: RuntimeException) {
                report(operation = "Effect cleanup failed after enable failed", error = cleanup, session = sessionId)
                return
            }
            report(operation = "Enable failed", error = error, session = sessionId)
            return
        }
        refresh()
    }

    fun disable() {
        clearRequestAndRelease()
    }

    private fun clearRequestAndRelease(): Boolean {
        val session = state.value.attemptedSessionId
        updateState {
            it.copy(
                requested = false,
                attemptedSessionId = null,
                attached = false,
                reading = null,
                enableConfirmed = false,
                message = null,
            )
        }
        try {
            releaseEffect(session = session)
            return true
        } catch (error: RuntimeException) {
            report(operation = "Effect cleanup failed", error = error, session = session)
            return false
        }
    }

    fun setDepth(
        value: Int,
    ) {
        if (state.value.externalLabReserved) return
        val depth = value.coerceIn(0, 100)
        val current = state.value
        if (depth == current.depth) return
        updateState {
            it.copy(depth = depth)
        }
        val attached = effect ?: return
        if (!current.awakened || current.reading?.adjustable != true) return
        try {
            attached.setDepth(depth)
            mutableState.update {
                it.copy(message = null)
            }
        } catch (error: RuntimeException) {
            if (current.engine == ProbeEngine.DYNAMICS_PROCESSING && !clearRequestAndRelease()) return
            report(operation = "Depth update failed", error = error, session = current.attemptedSessionId)
        }
        refresh()
    }

    fun stop(): Boolean {
        val effectReleased = !state.value.requested || clearRequestAndRelease()
        val playing = tone
        tone = null
        mutableState.update {
            it.copy(toneSessionId = null, playingAmplitude = null)
        }
        try {
            playing?.close()
        } catch (error: RuntimeException) {
            report(operation = "Test tone cleanup failed", error = error)
            return false
        }
        return effectReleased
    }

    fun restoreDiagnosticControls(
        original: ProbeState,
    ) {
        check(!state.value.requested && tone == null)
        updateState {
            it.copy(
                engine = original.engine,
                mode = original.mode,
                experiment = original.experiment,
                depth = original.depth,
                externalSession = original.externalSession,
                message = original.message,
            )
        }
    }

    private fun releaseEffect(
        session: Int? = state.value.attemptedSessionId,
    ) {
        ++generation
        val attached = effect
        effect = null
        if (attached != null) {
            attached.close()
            diagnostics.event("RESOURCE_RELEASE", session) { "resource=effect_handle action=closed" }
        }
    }

    private fun refresh(
        interrupted: Boolean = false,
    ) {
        val attached = effect ?: return
        try {
            val reading = attached.read()
            updateState { current ->
                val lostEffect = current.enableConfirmed &&
                    (interrupted || !reading.enabled || !reading.controllable)
                current.copy(
                    reading = reading,
                    enableConfirmed = current.enableConfirmed && !lostEffect,
                    message = if (lostEffect) "Effect interrupted. Disable and try again." else current.message,
                )
            }
        } catch (error: RuntimeException) {
            val session = state.value.attemptedSessionId
            if (state.value.engine == ProbeEngine.DYNAMICS_PROCESSING && !clearRequestAndRelease()) return
            updateState {
                it.copy(reading = null, enableConfirmed = false)
            }
            report(operation = "Effect readback failed", error = error, session = session)
        }
    }

    private fun report(
        operation: String,
        error: RuntimeException,
        session: Int? = state.value.attemptedSessionId,
    ) {
        val reason = error.message ?: error.javaClass.simpleName
        diagnostics.event("ERROR", session) {
            "operation=\"$operation\" exception=${error.javaClass.simpleName} detail=\"$reason\""
        }
        mutableState.update {
            it.copy(message = "$operation. $reason")
        }
    }
}
