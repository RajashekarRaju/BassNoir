package com.developersbreach.bassnoir.feasibility.diagnostics

import android.os.SystemClock
import com.developersbreach.bassnoir.audio.diagNumber
import com.developersbreach.bassnoir.audio.engine.ProbeEngine
import com.developersbreach.bassnoir.audio.session.ProbeMode
import com.developersbreach.bassnoir.feasibility.probe.AudioProbeController
import com.developersbreach.bassnoir.feasibility.probe.DynamicsExperiment
import com.developersbreach.bassnoir.feasibility.probe.ProbeState
import com.developersbreach.bassnoir.feasibility.visualization.SpectrumReading
import java.util.UUID
import kotlin.math.log10
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal const val DIAGNOSTIC_STEP_MS = 6_000L
private const val READY_TIMEOUT_MS = 12_000L
private const val POLL_MS = 100L
private const val MIN_WINDOW_SPAN_MS = 2_500L
private const val MIN_WINDOW_SAMPLES = 20

internal data class DiagnosticStep(
    val awakened: Boolean,
    val depth: Int,
)

internal val diagnosticExperiments = listOf(
    DynamicsExperiment.PCM_FULL,
    DynamicsExperiment.PCM_HALF,
    DynamicsExperiment.ORIGINAL,
    DynamicsExperiment.REVERSED,
    DynamicsExperiment.INDIVIDUAL,
)

internal fun diagnosticSteps(
    experiment: DynamicsExperiment,
): List<DiagnosticStep> {
    return if (experiment.control) {
        listOf(DiagnosticStep(awakened = false, depth = 0))
    } else {
        listOf(
            DiagnosticStep(awakened = false, depth = 0),
            DiagnosticStep(awakened = true, depth = 0),
            DiagnosticStep(awakened = true, depth = 50),
            DiagnosticStep(awakened = true, depth = 100),
            DiagnosticStep(awakened = true, depth = 0),
            DiagnosticStep(awakened = false, depth = 0),
        )
    }
}

internal data class AutomatedDiagnosticStatus(
    val running: Boolean = false,
    val experiment: DynamicsExperiment? = null,
    val step: Int = 0,
    val remainingMs: Long? = null,
    val progress: Float = 0f,
    val route: String? = null,
    val message: String? = null,
)

// Commands and capture share the feasibility controller's main-thread ownership.
internal class AutomatedDiagnostics(
    private val scope: CoroutineScope,
    private val probe: AudioProbeController,
    private val spectrum: StateFlow<SpectrumReading>,
    private val isCapturing: () -> Boolean,
    private val diagnostics: ProbeDiagnostics,
    private val now: () -> Long = SystemClock::elapsedRealtime,
) {

    private val mutableStatus = MutableStateFlow(AutomatedDiagnosticStatus())
    val status = mutableStatus.asStateFlow()
    private var job: Job? = null

    fun start() {
        val original = probe.state.value
        if (!diagnostics.enabled || !probe.experimentsEnabled || status.value.running ||
            original.externalLabReserved || original.requested || original.toneSessionId != null
        ) {
            return
        }
        mutableStatus.value = AutomatedDiagnosticStatus(running = true)
        job = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            run(original = original)
        }
    }

    fun cancel(
        reason: String = "user_stop",
    ) {
        job?.cancel(CancellationException(reason))
    }

    fun refreshRoute() {
        if (!status.value.running) {
            mutableStatus.value = status.value.copy(route = diagnostics.route().takeUnless { it == "unknown" })
        }
    }

    private suspend fun run(
        original: ProbeState,
    ) {
        val runId = UUID.randomUUID().toString()
        val start = now()
        val results = mutableListOf<DiagnosticStepResult>()
        val failed = mutableMapOf<DynamicsExperiment, String>()
        diagnostics.auto = AutoLogContext(runId = runId)
        var event = "AUTO_RUN_COMPLETE"
        var outcome = "completed"
        var cleanupSucceeded = true
        try {
            log(category = "AUTO_RUN_START", start = start) {
                "planned_experiments=${diagnosticExperiments.size} step_duration_ms=$DIAGNOSTIC_STEP_MS"
            }
            probe.selectEngine(ProbeEngine.DYNAMICS_PROCESSING)
            probe.selectMode(ProbeMode.OWNED)
            var stepOffset = 0
            for (experiment in diagnosticExperiments) {
                val experimentStart = now()
                val steps = diagnosticSteps(experiment = experiment)
                diagnostics.auto = AutoLogContext(runId = runId, experiment = experiment.name)
                mutableStatus.value = status.value.copy(experiment = experiment, step = 0, remainingMs = null)
                log(category = "EXPERIMENT_START", start = experimentStart) { "planned_steps=${steps.size}" }
                try {
                    probe.selectExperiment(experiment)
                    probe.setDepth(0)
                    probe.toggleTone()
                    checkState(condition = probe.state.value.toneSessionId != null) { "Test tone did not start." }
                    for ((index, step) in steps.withIndex()) {
                        diagnostics.auto = AutoLogContext(
                            runId = runId,
                            experiment = experiment.name,
                            stepId = (index + 1).toString(),
                        )
                        results += runStep(
                            experiment = experiment,
                            step = step,
                            stepId = index + 1,
                            stepIndex = stepOffset + index,
                        )
                    }
                } catch (failure: DiagnosticFailure) {
                    failed[experiment] = failure.message.orEmpty()
                    log(category = "AUTO_RUN_ERROR", start = start) { "recoverable=true reason=\"${failure.message}\"" }
                } finally {
                    diagnostics.auto = AutoLogContext(runId = runId, experiment = experiment.name)
                    val stopped = releaseExperiment()
                    cleanupSucceeded = cleanupSucceeded && stopped
                    log(category = "EXPERIMENT_END", start = experimentStart) {
                        "completed_steps=${results.count { it.experiment == experiment }} resources_released=$stopped"
                    }
                    checkState(condition = stopped) { "Could not release experiment resources." }
                }
                stepOffset += steps.size
            }
            if (failed.isNotEmpty()) outcome = "completed_with_failures"
        } catch (cancelled: CancellationException) {
            event = "AUTO_RUN_CANCELLED"
            outcome = cancelled.message ?: "cancelled"
            throw cancelled
        } catch (error: RuntimeException) {
            event = "AUTO_RUN_ERROR"
            outcome = error.message ?: "diagnostic_error"
        } finally {
            // A cancelled run must leave the engine and tone off even when the activity is stopping.
            val stopped = releaseExperiment() && cleanupSucceeded
            summarize(runId = runId, results = results, failures = failed, start = start)
            diagnostics.auto = AutoLogContext(runId = runId)
            log(category = event, start = start) {
                "terminal=true status=\"$outcome\" completed_steps=${results.size} resources_released=$stopped"
            }
            diagnostics.auto = null
            probe.restoreDiagnosticControls(original)
            mutableStatus.value = status.value.copy(
                running = false,
                remainingMs = null,
                message = when (event) {
                    "AUTO_RUN_COMPLETE" -> {
                        if (failed.isEmpty()) "Diagnostics complete" else "Diagnostics completed with failures"
                    }

                    "AUTO_RUN_CANCELLED" -> {
                        if (outcome == "output_route_changed") {
                            "Diagnostics cancelled · output route changed"
                        } else {
                            "Diagnostics stopped"
                        }
                    }

                    else -> {
                        "Diagnostics failed · $outcome"
                    }
                },
            )
        }
    }

    private suspend fun runStep(
        experiment: DynamicsExperiment,
        step: DiagnosticStep,
        stepId: Int,
        stepIndex: Int,
    ): DiagnosticStepResult {
        val preparingAt = now()
        var startedAt: Long? = null
        var stepStatus = "incomplete"
        mutableStatus.value = status.value.copy(step = stepId, remainingMs = null)
        try {
            if (!step.awakened && probe.state.value.requested) probe.disable()
            probe.setDepth(step.depth)
            if (step.awakened && !probe.state.value.requested) probe.requestEnable()
            val configured = probe.state.value
            checkConfiguration(step = step)
            val revision = configured.measurementRevision
            val target = checkNotNull(configured.spectrumTarget)
            await(label = "dual capture readiness") {
                checkConfiguration(step = step)
                val capture = spectrum.value
                checkState(condition = capture.target != target || isCapturing()) {
                    capture.message ?: "Capture is unavailable."
                }
                validateRoute(requireKnown = false) && capture.target == target &&
                    capture.measurementRevision == revision && capture.individual?.hasSignal == true &&
                    capture.global?.hasSignal == true
            }
            val measurementStart = now()
            startedAt = measurementStart
            val end = measurementStart + DIAGNOSTIC_STEP_MS
            log(category = "STEP_START", start = measurementStart) {
                "requested_awakened=${step.awakened} requested_depth=${step.depth} duration_ms=$DIAGNOSTIC_STEP_MS " +
                    "preparation_ms=${measurementStart - preparingAt}"
            }
            val samples = mutableListOf<DiagnosticCaptureSample>()
            var valid: BassAverages? = null
            while (true) {
                checkConfiguration(step = step)
                validateRoute(requireKnown = true)
                val capture = spectrum.value
                val time = now()
                capture.diagnosticSample
                    ?.takeIf {
                        capture.target == target && it.revision == revision && it.elapsedMs in measurementStart..end &&
                            (samples.lastOrNull()?.elapsedMs ?: Long.MIN_VALUE) < it.elapsedMs
                    }?.let(samples::add)
                val window = capture.bassAverages
                if (capture.target == target && window != null && window.revision == revision &&
                    window.endedAtMs in (measurementStart + BASS_WINDOW_MS)..end &&
                    window.individual.isValid() && window.global.isValid() &&
                    window.individual?.sampleCount == window.global?.sampleCount
                ) {
                    valid = window
                }
                val remaining = (end - time).coerceAtLeast(0)
                mutableStatus.value = status.value.copy(
                    remainingMs = remaining,
                    progress = (stepIndex + (1f - remaining.toFloat() / DIAGNOSTIC_STEP_MS)) / totalSteps,
                )
                if (remaining == 0L) break
                delay(minOf(POLL_MS, remaining).milliseconds)
            }
            val window = valid ?: throw DiagnosticFailure("No valid paired three-second window.")
            val inWindow = samples.filter { it.elapsedMs in (window.endedAtMs - BASS_WINDOW_MS)..window.endedAtMs }
            val result = DiagnosticStepResult(
                experiment = experiment,
                step = step,
                stepId = stepId,
                sourceSession = target.sessionId,
                effectSession = configured.attemptedSessionId,
                individual = TapResult(
                    fftAverage = checkNotNull(window.individual),
                    samples = inWindow.map { it.individual },
                ),
                global = TapResult(fftAverage = checkNotNull(window.global), samples = inWindow.map { it.global }),
                matchedChannels = probe.state.value.reading
                    ?.dynamics
                    ?.channels
                    ?.size ?: 0,
            )
            log(category = "STEP_RESULT", start = measurementStart) {
                "status=valid measurement=native_fft_average capture_pair=true " +
                    "diagnostic_samples=${inWindow.size} window_ms=$BASS_WINDOW_MS " +
                    "window_end_elapsed_ms=${window.endedAtMs} ${window.individual.describe(
                        "individual",
                    )} ${window.global.describe("global")}"
            }
            for ((source, tap) in listOf("individual" to result.individual, "global" to result.global)) {
                log(category = "STEP_RESULT", start = measurementStart) {
                    "source=$source waveform_dbfs=${tap.waveform.formatLevels()} " +
                        "native_peak_rms_dbfs=${tap.native.formatLevels()} " +
                        "waveform_samples=${tap.waveformSamples} native_peak_rms_samples=${tap.nativeSamples}"
                }
            }
            logReadback(start = measurementStart)
            stepStatus = "valid"
            return result
        } catch (failure: DiagnosticFailure) {
            stepStatus = "failed"
            log(
                category = "STEP_RESULT",
                start = startedAt ?: preparingAt,
            ) { "status=failed reason=\"${failure.message}\"" }
            logReadback(start = startedAt ?: preparingAt)
            throw failure
        } finally {
            log(category = "STEP_END", start = startedAt ?: preparingAt) { "status=$stepStatus" }
        }
    }

    private fun checkConfiguration(
        step: DiagnosticStep,
    ) {
        val current = probe.state.value
        checkState(
            condition = current.toneSessionId != null && current.depth == step.depth &&
                current.requested == step.awakened && current.awakened == step.awakened,
        ) { current.message ?: "Requested state or depth was not applied." }
        if (step.awakened) {
            val discrepancies = current.reading?.dynamics?.discrepancies
            checkState(
                condition = discrepancies != null && discrepancies.isNotEmpty() && discrepancies.all { it.isEmpty() },
            ) {
                if (discrepancies.isNullOrEmpty()) {
                    "DynamicsProcessing readback unavailable."
                } else {
                    discrepancies.withIndex().filter { it.value.isNotEmpty() }.joinToString(" ") {
                        "channel_${it.index}_discrepancies=[${it.value.joinToString(",")}]"
                    }
                }
            }
        }
    }

    private fun validateRoute(
        requireKnown: Boolean,
    ): Boolean {
        val route = diagnostics.route()
        val previous = status.value.route
        if (!route.startsWith("track:")) {
            if (requireKnown) {
                throw CancellationException("output_route_unavailable")
            }
            return false
        }
        if (previous != null && previous != route) {
            log(
                category = "AUTO_RUN_ERROR",
                start = now(),
            ) { "reason=output_route_changed previous_route=$previous observed_route=$route" }
            throw CancellationException("output_route_changed")
        }
        if (previous == null) {
            mutableStatus.value = status.value.copy(route = route)
        }
        return true
    }

    private suspend fun await(
        label: String,
        ready: () -> Boolean,
    ) {
        val deadline = now() + READY_TIMEOUT_MS
        while (!ready()) {
            val remaining = deadline - now()
            checkState(condition = remaining > 0) { "Timed out waiting for $label." }
            delay(minOf(POLL_MS, remaining).milliseconds)
        }
    }

    private suspend fun releaseExperiment(): Boolean {
        return withContext(NonCancellable) {
            val stopped = probe.stop()
            val captureReleased = withTimeoutOrNull(READY_TIMEOUT_MS.milliseconds) {
                while (isCapturing()) {
                    delay(POLL_MS.milliseconds)
                }
                true
            } == true
            stopped && captureReleased
        }
    }

    private fun logReadback(
        start: Long,
    ) {
        val effect = probe.state.value.reading
            ?.dynamics ?: return
        effect.actualDiagnostics.forEachIndexed { channel, actual ->
            log(category = "STEP_RESULT", start = start) {
                "channel=$channel requested_settings=\"${effect.requestedDiagnostics ?: "-"}\" " +
                    "actual_settings=\"$actual\" discrepancies=[${effect.discrepancies
                        ?.getOrNull(channel)
                        ?.joinToString(",") ?: "-"}]"
            }
        }
    }

    private fun summarize(
        runId: String,
        results: List<DiagnosticStepResult>,
        failures: Map<DynamicsExperiment, String>,
        start: Long,
    ) {
        for (experiment in diagnosticExperiments) {
            diagnostics.auto = AutoLogContext(runId = runId, experiment = experiment.name)
            val measured = results.filter { it.experiment == experiment }
            val planned = diagnosticSteps(experiment = experiment).size
            val state = when {
                failures.containsKey(experiment) -> "failed"
                measured.size == planned -> "complete"
                else -> "incomplete"
            }
            log(category = "EXPERIMENT_RESULT", start = start) {
                "status=$state completed_steps=${measured.size} planned_steps=$planned " +
                    "matched_channel_readbacks=${measured.sumOf {
                        it.matchedChannels
                    }} reason=\"${failures[experiment] ?: "-"}\""
            }
            val baseline = if (experiment == DynamicsExperiment.PCM_HALF) {
                results.firstOrNull { it.experiment == DynamicsExperiment.PCM_FULL }
            } else {
                measured.firstOrNull { it.stepId == 1 }
            }
            val comparisons = if (experiment == DynamicsExperiment.PCM_HALF) {
                measured
            } else {
                measured.drop(1)
            }
            for (result in comparisons) {
                diagnostics.auto = AutoLogContext(
                    runId = runId,
                    experiment = experiment.name,
                    stepId = result.stepId.toString(),
                )
                for (source in listOf("individual", "global")) {
                    val tap = if (source == "individual") result.individual else result.global
                    val reference = if (source == "individual") baseline?.individual else baseline?.global
                    log(category = "EXPERIMENT_RESULT", start = start) {
                        val comparison = if (experiment.control) "half_minus_full" else "step_minus_dormant"
                        "comparison=$comparison source=$source step_awakened=${result.step.awakened} " +
                            "step_depth=${result.step.depth} baseline_available=${reference != null} " +
                            "measured_source_session=${result.sourceSession} " +
                            "measured_effect_session=${result.effectSession ?: "-"} " +
                            "baseline_source_session=${baseline?.sourceSession ?: "-"} " +
                            "fft_delta_db=${tap.fftDeltaFrom(reference).formatLevels()} " +
                            "waveform_delta_db=${tap.waveform.deltaFrom(reference?.waveform).formatLevels()} " +
                            "native_delta_db=${tap.native.deltaFrom(reference?.native).formatLevels()}"
                    }
                }
            }
        }
    }

    private fun log(
        category: String,
        start: Long,
        details: () -> String,
    ) {
        diagnostics.event(category) {
            "route=${status.value.route ?: diagnostics.route()} elapsed_ms=${now() - start} ${details()}"
        }
    }

    private class DiagnosticFailure(
        message: String,
    ) : RuntimeException(message)

    private fun checkState(
        condition: Boolean,
        message: () -> String,
    ) {
        if (!condition) {
            throw DiagnosticFailure(message())
        }
    }
}

private val totalSteps = diagnosticExperiments
    .sumOf {
        diagnosticSteps(experiment = it).size
    }.toFloat()

private fun BassAverage?.isValid(): Boolean {
    return this != null && sampleCount >= MIN_WINDOW_SAMPLES && sampleSpanMs >= MIN_WINDOW_SPAN_MS
}

private data class DiagnosticStepResult(
    val experiment: DynamicsExperiment,
    val step: DiagnosticStep,
    val stepId: Int,
    val sourceSession: Int,
    val effectSession: Int?,
    val individual: TapResult,
    val global: TapResult,
    val matchedChannels: Int,
)

private class TapResult(
    fftAverage: BassAverage,
    samples: List<TapMetrics>,
) {

    val fft: Map<String, Double> = buildMap {
        put("bass", fftAverage.levelDb?.toDouble() ?: Double.NEGATIVE_INFINITY)
        fftAverage.bins.forEach {
            put("bin_${diagNumber(value = it.frequencyHz)}_hz", it.levelDb?.toDouble() ?: Double.NEGATIVE_INFINITY)
        }
        fftAverage.reference?.let {
            put(
                "reference_${diagNumber(value = it.frequencyHz)}_hz",
                it.levelDb?.toDouble() ?: Double.NEGATIVE_INFINITY,
            )
        }
    }
    val waveform = meanLevels(samples = samples.map { it.waveform })
    val native = meanLevels(samples = samples.map { it.native })
    val waveformSamples = samples.count { it.waveform.isNotEmpty() }
    val nativeSamples = samples.count { it.native.isNotEmpty() }

    fun fftDeltaFrom(
        reference: TapResult?,
    ): Map<String, Double?> {
        val delta = fft.deltaFrom(reference?.fft)
        val bins = fft.keys.filter {
            it.startsWith("bin_")
        }
        val referenceBins = reference
            ?.fft
            ?.keys
            .orEmpty()
            .filter {
                it.startsWith("bin_")
            }
        return if (bins == referenceBins) delta else delta + ("bass" to null)
    }
}

private fun meanLevels(
    samples: List<Map<String, Double>>,
): Map<String, Double> {
    return samples
        .flatMap { it.entries }
        .groupBy({ it.key }, { it.value })
        .mapValues { (_, amplitudes) ->
            10 * log10(amplitudes.map { it * it }.average())
        }
}

private fun Map<String, Double>.deltaFrom(
    reference: Map<String, Double>?,
): Map<String, Double?> {
    return (keys + reference.orEmpty().keys).associateWith { key ->
        val sample = this[key]
        val baseline = reference?.get(key)
        if (sample?.isFinite() == true && baseline?.isFinite() == true) sample - baseline else null
    }
}

private fun Map<String, Double?>.formatLevels(): String {
    return if (isEmpty()) {
        "-"
    } else {
        entries.joinToString(",", "[", "]") { (key, value) ->
            "$key:${if (value == Double.NEGATIVE_INFINITY) {
                "-inf"
            } else {
                diagNumber(value = value)
            }}"
        }
    }
}
