package com.developersbreach.bassnoir.feasibility.diagnostics

import com.developersbreach.bassnoir.audio.diagNumber
import com.developersbreach.bassnoir.feasibility.probe.DynamicsExperiment
import com.developersbreach.bassnoir.feasibility.probe.ProbeState
import java.util.zip.CRC32
import kotlin.math.log10

internal const val BASS_DIAG_TAG = "BassNoirDiag"

internal data class AutoLogContext(
    val runId: String,
    val experiment: String = "-",
    val stepId: String = "-",
)

internal class ProbeDiagnostics(
    private val sink: ((String) -> Unit)? = null,
    private val expectedRoute: () -> String = { "unknown" },
) {

    private val testId = System.currentTimeMillis()
    private var lastRoute: String? = null
    var state: (() -> ProbeState)? = null
    var ownedRoute: (() -> String?)? = null
    var auto: AutoLogContext? = null
    val enabled: Boolean get() = sink != null

    fun event(
        category: String,
        session: Int? = null,
        details: () -> String,
    ) {
        val log = sink ?: return
        val context = state?.invoke()
        val experiment = context?.experiment?.takeIf { context.comparesOwnedSessionToGlobal }
        val order = when (experiment) {
            DynamicsExperiment.ORIGINAL, DynamicsExperiment.INDIVIDUAL -> "visualizers_first"
            DynamicsExperiment.REVERSED -> "recreate_global_after_effect"
            else -> "-"
        }
        val effectTarget = when (experiment) {
            DynamicsExperiment.ORIGINAL, DynamicsExperiment.REVERSED -> "global"
            DynamicsExperiment.INDIVIDUAL -> "individual"
            DynamicsExperiment.PCM_FULL, DynamicsExperiment.PCM_HALF -> "disabled"
            null -> "-"
        }
        log(
            "event=$category ts_ms=${System.currentTimeMillis()} test_id=$testId " +
                (auto?.let { "run_id=${it.runId} experiment_id=${it.experiment} step_id=${it.stepId} " } ?: "") +
                "session=${session ?: context?.attemptedSessionId ?: context?.selectedSessionId ?: "-"} " +
                "source_session=${context?.selectedSessionId ?: "-"} " +
                "effect_session=${context?.attemptedSessionId ?: "-"} " +
                "engine=${context?.engine?.name ?: "-"} mode=${context?.mode?.name ?: "-"} " +
                "requested=${context?.requested ?: "-"} awakened=${context?.awakened ?: "-"} " +
                "depth=${context?.depth ?: "-"} revision=${context?.measurementRevision ?: "-"} " +
                "experiment=${experiment?.name ?: "-"} init_order=$order effect_target=$effectTarget " +
                "pcm_amplitude=${context?.playingAmplitude?.name ?: "-"} " +
                "pcm_scale=${context?.playingAmplitude?.scale ?: "-"} " +
                details(),
        )
    }

    fun route(): String {
        if (!enabled) return "unknown"
        val route = runCatching { ownedRoute?.invoke() ?: expectedRoute() }.getOrDefault("unknown")
        if (route != lastRoute) {
            lastRoute = route
            event(category = "AUDIO_ROUTE") { "route=$route" }
        }
        return route
    }
}

internal fun diagPcmDbfs(
    amplitude: Double,
): String {
    return diagNumber(
        value = amplitude.takeIf { it > 0.0 }?.let {
            20 * log10(it)
        },
    )
}

internal fun ByteArray.diagChecksum(): String {
    return CRC32()
        .apply {
            update(this@diagChecksum)
        }.value
        .toString(16)
}

internal data class DiagnosticCaptureSample(
    val elapsedMs: Long,
    val revision: Long,
    val individual: TapMetrics,
    val global: TapMetrics,
)

internal data class TapMetrics(
    val waveform: Map<String, Double>,
    val native: Map<String, Double>,
)

internal fun BassAverage?.describe(
    source: String,
): String {
    val bins = this?.bins.orEmpty().joinToString(",") {
        "${diagNumber(value = it.frequencyHz)}:${it.levelDb?.let(::diagNumber) ?: "-inf"}"
    }
    return "${source}_samples=${this?.sampleCount ?: 0} ${source}_span_ms=${this?.sampleSpanMs ?: 0} " +
        "${source}_bass_db_rel=${if (this == null) {
            "-"
        } else {
            levelDb?.let(::diagNumber) ?: "-inf"
        }} " +
        "${source}_bins_hz_db_rel=[$bins] ${source}_reference_hz=${diagNumber(value = this?.reference?.frequencyHz)} " +
        "${source}_reference_db_rel=${this?.reference?.let {
            it.levelDb?.let(::diagNumber) ?: "-inf"
        } ?: "-"}"
}
