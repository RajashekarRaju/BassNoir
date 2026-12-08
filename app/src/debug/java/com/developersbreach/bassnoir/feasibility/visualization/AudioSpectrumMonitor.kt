package com.developersbreach.bassnoir.feasibility.visualization

import android.media.audiofx.Visualizer
import android.os.SystemClock
import android.util.Log
import com.developersbreach.bassnoir.audio.AUDIO_PROBE_TAG
import com.developersbreach.bassnoir.audio.diagNumber
import com.developersbreach.bassnoir.audio.session.SpectrumTarget
import com.developersbreach.bassnoir.feasibility.diagnostics.BASS_WINDOW_MS
import com.developersbreach.bassnoir.feasibility.diagnostics.BassMeasurementWindow
import com.developersbreach.bassnoir.feasibility.diagnostics.DiagnosticCaptureSample
import com.developersbreach.bassnoir.feasibility.diagnostics.ProbeDiagnostics
import com.developersbreach.bassnoir.feasibility.diagnostics.TapMetrics
import com.developersbreach.bassnoir.feasibility.diagnostics.describe
import com.developersbreach.bassnoir.feasibility.diagnostics.diagChecksum
import com.developersbreach.bassnoir.feasibility.diagnostics.diagPcmDbfs
import com.developersbreach.bassnoir.feasibility.probe.GlobalVisualizerOrder
import com.developersbreach.bassnoir.feasibility.probe.ProbeState
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive

// The activity owns the taps. Only the reversed-order experiment recreates a tap on enable.
internal class AudioSpectrumMonitor(
    private val diagnostics: ProbeDiagnostics = ProbeDiagnostics(),
) : GlobalVisualizerOrder {

    private class Capture(
        val target: SpectrumTarget,
        var global: SpectrumTap?,
    ) {

        var canRecreateGlobal = false
    }

    private val mutableState = MutableStateFlow(SpectrumReading())
    val state = mutableState.asStateFlow()
    private var activeCapture: Capture? = null
    val isCapturing: Boolean get() = activeCapture != null

    override fun releaseBeforeEffect(
        target: SpectrumTarget,
    ) {
        val capture = activeCapture?.takeIf { it.target == target }
        val previous = capture?.global
        diagnostics.event("TEST_CONTEXT", 0) {
            "action=initialization_sequence step=release_global_before_effect present=${previous != null} " +
                "capture_active=${capture != null}"
        }
        if (capture == null) return
        capture.global = null
        previous?.close()
        capture.canRecreateGlobal = previous?.released != false
    }

    override fun recreateAfterEffect(
        target: SpectrumTarget,
        effectEnabled: Boolean,
    ) {
        val capture = activeCapture?.takeIf { it.target == target && it.canRecreateGlobal }
        diagnostics.event("TEST_CONTEXT", 0) {
            "action=initialization_sequence step=recreate_global_after_effect " +
                "effect_confirmed_enabled=$effectEnabled recreate=${capture != null}"
        }
        if (capture == null) return
        capture.canRecreateGlobal = false
        capture.global = openTap(sessionId = 0, source = "global", sequence = "after_effect_attempt")
    }

    fun clear() {
        mutableState.value = SpectrumReading()
    }

    fun requirePermission() {
        diagnostics.event("TEST_CONTEXT") { "action=waiting_for_record_audio_permission" }
        mutableState.value = SpectrumReading(message = "Audio permission is needed for the live spectrum.")
    }

    suspend fun capture(
        target: SpectrumTarget,
        state: StateFlow<ProbeState>,
        onGlobalPeak: ((revision: Long, peakMb: Int) -> Unit)? = null,
    ) {
        var previous = SpectrumReading(target = target, message = "Waiting for live audio…")
        val measurements = BassMeasurementWindow()
        mutableState.value = previous
        val individual = if (target.sessionId > 0) {
            openTap(sessionId = target.sessionId, source = "individual")
        } else {
            null
        }
        val global = if (target.sessionId == 0 || target.compareGlobal) {
            openTap(
                sessionId = 0,
                source = "global",
                sequence = if (state.value.requested) {
                    "capture_started_after_effect_request"
                } else {
                    "before_effect_request"
                },
            )
        } else {
            null
        }
        val capture = Capture(target, global)
        activeCapture = capture
        var previousGlobal: SpectrumTap? = null
        var nextCaptureLog = 0L
        try {
            while (currentCoroutineContext().isActive &&
                (individual?.isOpen == true || capture.global?.isOpen == true)
            ) {
                val probe = state.value
                if (probe.spectrumTarget != target) break
                val global = capture.global
                val start = SystemClock.elapsedRealtimeNanos()
                val individualRate = individual?.readFft()
                val globalRate = global?.readFft()
                val pollNanos = SystemClock.elapsedRealtimeNanos() - start
                val individualFft = individual?.let { tap ->
                    individualRate?.let(tap::decode)
                }
                val globalFft = global?.let { tap ->
                    globalRate?.let(tap::decode)
                }
                val selected = selectLiveSpectra(
                    target = target,
                    individual = individualFft,
                    global = globalFft,
                    pollNanos = pollNanos,
                )
                val now = SystemClock.elapsedRealtime()
                val pairedRequired = diagnostics.auto != null && target.compareGlobal
                val windowInput = if (pairedRequired && (selected.individual == null || selected.global == null)) {
                    selected.copy(individual = null, global = null)
                } else {
                    selected
                }
                val averages = measurements.update(windowInput, probe.measurementRevision, now)
                var diagnosticSample = previous.diagnosticSample?.takeIf { it.revision == probe.measurementRevision }
                measurements.resetReason?.let { reason ->
                    diagnostics.event("MEASUREMENT_WINDOW", target.sessionId) {
                        "action=reset reason=$reason window_ms=$BASS_WINDOW_MS route=${diagnostics.route()}"
                    }
                }
                if (averages != null && averages !== previous.bassAverages) {
                    diagnostics.event("MEASUREMENT_WINDOW", target.sessionId) {
                        "action=publish window_ms=$BASS_WINDOW_MS window_end_elapsed_ms=$now " +
                            "has_samples=${averages.individual != null || averages.global != null} " +
                            "route=${diagnostics.route()} " +
                            "${averages.individual.describe("individual")} ${averages.global.describe("global")}"
                    }
                }
                // Meter and emergency stop run every poll, regardless of FFT validity or logging cadence.
                val logNow = diagnostics.enabled && now >= nextCaptureLog
                individual?.pollNative(probe.measurementRevision, now, logNow)
                global?.pollNative(
                    probe.measurementRevision,
                    now,
                    logNow,
                    onGlobalPeak?.let { report ->
                        { peak ->
                            report(probe.measurementRevision, peak)
                        }
                    },
                )
                if (logNow) {
                    nextCaptureLog = now + 1_000
                    diagnostics.route()
                    if (individual != null && global != null) {
                        diagnostics.event("CAPTURE_SAMPLE", target.sessionId) {
                            "source=pair individual_session=${target.sessionId} global_session=0 " +
                                "poll_span_us=${pollNanos / 1_000} " +
                                "read_midpoint_gap_us=${individual.midpointGapUs(global)} " +
                                "fft_exact_match=${individual.sameFftBytes(global)} " +
                                "accepted_pair=${selected.individual != null && selected.global != null}"
                        }
                    }
                    val individualMetrics = individual?.logSample(individualFft)
                    val globalMetrics = global?.logSample(globalFft)
                    if (selected.individual != null && selected.global != null &&
                        individualMetrics != null && globalMetrics != null
                    ) {
                        diagnosticSample = DiagnosticCaptureSample(
                            elapsedMs = now,
                            revision = probe.measurementRevision,
                            individual = individualMetrics,
                            global = globalMetrics,
                        )
                    }
                }
                val sameTaps = previousGlobal === global &&
                    (previous.individual == null) == (selected.individual == null) &&
                    (previous.global == null) == (selected.global == null)
                previous = selected.copy(
                    individual = selected.individual?.smoothFrom(previous.individual.takeIf { sameTaps }),
                    global = selected.global?.smoothFrom(previous.global.takeIf { sameTaps }),
                    bassAverages = averages,
                    measurementRevision = probe.measurementRevision,
                    diagnosticSample = diagnosticSample,
                )
                previousGlobal = global
                mutableState.value = previous
                delay(65.milliseconds)
            }
        } finally {
            diagnostics.event("MEASUREMENT_WINDOW", target.sessionId) { "action=invalidate reason=capture_end" }
            individual?.close()
            capture.global?.close()
            if (activeCapture === capture) activeCapture = null
            clear()
        }
        if (currentCoroutineContext().isActive && state.value.spectrumTarget == target) {
            mutableState.value = SpectrumReading(target = target, message = "Spectrum unavailable for this session.")
        }
    }

    private fun openTap(
        sessionId: Int,
        source: String,
        sequence: String = "capture_start",
    ): SpectrumTap? {
        diagnostics.event("VISUALIZER_INIT", sessionId) {
            "action=attach_attempt source=$source sequence_step=$sequence " +
                "requested_session=$sessionId actual_session=unavailable"
        }
        return try {
            val visualizer = Visualizer(sessionId)
            try {
                val range = Visualizer.getCaptureSizeRange()
                val size = Integer.highestOneBit(range[1].coerceAtMost(maxOf(8192, range[0])))
                check(size >= range[0] && size >= 2) { "Invalid FFT capture size range." }
                val identity = System.identityHashCode(visualizer)
                val sizeResult = visualizer.setCaptureSize(size)
                diagnostics.event("VISUALIZER_CONFIG", sessionId) {
                    "source=$source visualizer=$identity api=setCaptureSize requested_size=$size " +
                        "supported_size=${range[0]}..${range[1]} result=$sizeResult"
                }
                checkVisualizer(operation = "setCaptureSize", result = sizeResult)
                val scalingResult = visualizer.setScalingMode(Visualizer.SCALING_MODE_AS_PLAYED)
                val scaling = runCatching { visualizer.scalingMode }
                diagnostics.event("VISUALIZER_CONFIG", sessionId) {
                    "source=$source visualizer=$identity api=setScalingMode " +
                        "requested_scaling=AS_PLAYED requested_scaling_code=${Visualizer.SCALING_MODE_AS_PLAYED} " +
                        "readback_scaling_code=${scaling.getOrNull() ?: "-"} result=$scalingResult"
                }
                checkVisualizer(operation = "setScalingMode", result = scalingResult)
                check(scaling.getOrThrow() == Visualizer.SCALING_MODE_AS_PLAYED) {
                    "Visualizer did not confirm as-played scaling."
                }
                val captureSize = visualizer.captureSize
                check(captureSize >= 2 && captureSize % 2 == 0) { "Invalid Visualizer FFT size." }
                val buffer = ByteArray(captureSize)
                val enabledResult = visualizer.setEnabled(true)
                diagnostics.event("VISUALIZER_INIT", sessionId) {
                    "action=set_enabled source=$source visualizer=$identity fft_buffer=${System.identityHashCode(
                        buffer,
                    )} " +
                        "capture_size=$captureSize rate_millihz=${runCatching {
                            visualizer.samplingRate
                        }.getOrNull() ?: "-"} " +
                        "enabled=${runCatching { visualizer.enabled }.getOrNull() ?: "-"} result=$enabledResult"
                }
                checkVisualizer(operation = "enable", result = enabledResult)
                val nativePeakRms = configureNativePeakRms(
                    visualizer = visualizer,
                    sessionId = sessionId,
                    source = source,
                )
                SpectrumTap(
                    sessionId = sessionId,
                    source = source,
                    visualizer = visualizer,
                    bytes = buffer,
                    diagnostics = diagnostics,
                    nativePeakRms = nativePeakRms,
                )
            } catch (error: RuntimeException) {
                try {
                    visualizer.release()
                    diagnostics.event("RESOURCE_RELEASE", sessionId) {
                        "resource=visualizer source=$source action=released_after_setup_failure"
                    }
                } catch (cleanup: RuntimeException) {
                    error.addSuppressed(cleanup)
                }
                throw error
            }
        } catch (error: RuntimeException) {
            diagnostics.event("ERROR", sessionId) {
                "source=$source operation=visualizer_attach exception=${error.javaClass.simpleName} detail=\"${error.message}\""
            }
            if (!diagnostics.enabled) {
                Log.w(AUDIO_PROBE_TAG, "Visualizer session=$sessionId unavailable", error)
            }
            null
        }
    }

    private fun configureNativePeakRms(
        visualizer: Visualizer,
        sessionId: Int,
        source: String,
    ): Boolean {
        if (!diagnostics.enabled) return false
        val mode = Visualizer.MEASUREMENT_MODE_PEAK_RMS
        val result = runCatching {
            visualizer.setMeasurementMode(mode)
        }
        val readback = runCatching { visualizer.measurementMode }
        diagnostics.event("VISUALIZER_CONFIG", sessionId) {
            "source=$source visualizer=${System.identityHashCode(visualizer)} api=setMeasurementMode " +
                "requested_mode=$mode readback_mode=${readback.getOrNull() ?: "-"} " +
                "result=${result.getOrNull() ?: "-"} " +
                "exception=${result.exceptionOrNull()?.javaClass?.simpleName ?: "-"} " +
                "readback_exception=${readback.exceptionOrNull()?.javaClass?.simpleName ?: "-"}"
        }
        return result.getOrNull() == Visualizer.SUCCESS && readback.getOrNull() == mode
    }
}

private class SpectrumTap(
    private val sessionId: Int,
    private val source: String,
    private val visualizer: Visualizer,
    private val bytes: ByteArray,
    private val diagnostics: ProbeDiagnostics,
    private val nativePeakRms: Boolean,
) : AutoCloseable {

    var isOpen = true
        private set
    var released = false
        private set
    private val identity = System.identityHashCode(visualizer)
    private val bufferIdentity = System.identityHashCode(bytes)
    private var fftResult: Int? = null
    private var fftStart = 0L
    private var fftEnd = 0L

    fun readFft(): Int? {
        if (!isOpen) return null
        fftResult = null
        return try {
            val rate = visualizer.samplingRate
            if (rate <= 0) return null
            if (diagnostics.enabled) fftStart = SystemClock.elapsedRealtimeNanos()
            val result = visualizer.getFft(bytes)
            if (diagnostics.enabled) fftEnd = SystemClock.elapsedRealtimeNanos()
            fftResult = result
            checkVisualizer(operation = "getFft", result = result)
            rate
        } catch (error: RuntimeException) {
            diagnostics.event("ERROR", sessionId) {
                "source=$source visualizer=$identity operation=getFft result=${fftResult ?: "-"} detail=\"${error.message}\""
            }
            // A failed FFT must not disable an otherwise available native peak meter.
            null
        }
    }

    fun decode(
        rate: Int,
    ): ProbeSpectrum {
        return decodeVisualizerFft(bytes = bytes, samplingRateMilliHz = rate)
    }

    fun sameFftBytes(
        other: SpectrumTap,
    ): Boolean? {
        return if (hasCurrentFft() && other.hasCurrentFft()) {
            bytes.contentEquals(other.bytes)
        } else {
            null
        }
    }

    fun midpointGapUs(
        other: SpectrumTap,
    ): Long? {
        return if (hasCurrentFft() && other.hasCurrentFft()) {
            ((other.fftStart + (other.fftEnd - other.fftStart) / 2) - (fftStart + (fftEnd - fftStart) / 2)) / 1_000
        } else {
            null
        }
    }

    private fun hasCurrentFft(): Boolean {
        return isOpen && fftResult == Visualizer.SUCCESS
    }

    private val meterWindow = NativeMeterWindow()
    private var latestNative = emptyMap<String, Double>()

    fun pollNative(
        revision: Long,
        now: Long,
        logNow: Boolean,
        onPeak: ((Int) -> Unit)? = null,
    ) {
        if (!isOpen || !nativePeakRms) return
        if (meterWindow.revision >= 0 && meterWindow.revision != revision) {
            logMeterSummary(reason = "revision_end")
        }
        latestNative = logNativePeakRms(onPeak = onPeak, revision = revision, now = now, logNow = logNow)
    }

    private fun logMeterSummary(
        reason: String,
    ) {
        if (meterWindow.revision < 0) return
        diagnostics.event("NATIVE_METER_SUMMARY", sessionId) {
            "source=$source reason=$reason meter_revision=${meterWindow.revision} " +
                "max_peak_mb=${meterWindow.maxPeakMb ?: "-"} over_scale_readings=${meterWindow.overScaleReadings} " +
                "valid_readings=${meterWindow.validReadings} " +
                "unavailable_readings=${meterWindow.unavailableReadings} " +
                "max_poll_gap_ms=${meterWindow.maxGapMs} history_ms=unknown"
        }
    }

    fun logSample(
        spectrum: ProbeSpectrum?,
    ): TapMetrics? {
        if (spectrum == null) return null
        diagnostics.event("CAPTURE_SAMPLE", sessionId) {
            "source=$source visualizer=$identity fft_buffer=$bufferIdentity capture_size=${bytes.size} " +
                "rate_hz=${diagNumber(value = spectrum.binSpacingHz * bytes.size)} " +
                "readback_scaling_code=${runCatching { visualizer.scalingMode }.getOrNull() ?: "-"} " +
                "enabled=${runCatching { visualizer.enabled }.getOrNull() ?: "-"} " +
                "fft_result=$fftResult fft_crc32=${bytes.diagChecksum()} " +
                "fft_start_ns=$fftStart fft_duration_us=${(fftEnd - fftStart) / 1_000}"
        }
        diagnostics.event("FFT_MEASUREMENT", sessionId) {
            "source=$source visualizer=$identity bin_spacing_hz=${diagNumber(value = spectrum.binSpacingHz)} " +
                spectrum.bassBins.joinToString(",", prefix = "fft_bins_hz_re_im_mag_db=[", postfix = "]") { bin ->
                    val nyquist = bin == bytes.size / 2
                    val real = if (nyquist) bytes[1].toInt() else bytes[2 * bin].toInt()
                    val imaginary = if (nyquist) 0 else bytes[2 * bin + 1].toInt()
                    val power = spectrum.power[bin]
                    "${diagNumber(value = bin * spectrum.binSpacingHz)}:$real:$imaginary:" +
                        "${diagNumber(value = sqrt(power))}:${diagNumber(
                            value = relativeDb(power = power).takeIf { it.isFinite() },
                        )}"
                }
        }
        val waveform = logWaveform(spectrum = spectrum)
        val native = latestNative
        return TapMetrics(waveform = waveform, native = native)
    }

    private fun logNativePeakRms(
        onPeak: ((Int) -> Unit)?,
        revision: Long,
        now: Long,
        logNow: Boolean,
    ): Map<String, Double> {
        try {
            val measurement = Visualizer.MeasurementPeakRms()
            val start = SystemClock.elapsedRealtimeNanos()
            val result = visualizer.getMeasurementPeakRms(measurement)
            val durationUs = (SystemClock.elapsedRealtimeNanos() - start) / 1_000
            meterWindow.record(revision, now, measurement.mPeak.takeIf { result == Visualizer.SUCCESS })
            if (logNow) {
                diagnostics.event("CAPTURE_SAMPLE", sessionId) {
                    val valid = result == Visualizer.SUCCESS
                    "source=$source visualizer=$identity api=getMeasurementPeakRms result=$result " +
                        "meter_revision=$revision meter_call_us=$durationUs resolution_mb=1 history_ms=unknown " +
                        "max_peak_mb=${meterWindow.maxPeakMb ?: "-"} " +
                        "over_scale_readings=${meterWindow.overScaleReadings} " +
                        "valid_readings=${meterWindow.validReadings} " +
                        "unavailable_readings=${meterWindow.unavailableReadings} " +
                        "max_poll_gap_ms=${meterWindow.maxGapMs} fft_available=${hasCurrentFft()} " +
                        "native_peak_mb=${measurement.mPeak.takeIf { valid } ?: "-"} " +
                        "native_rms_mb=${measurement.mRms.takeIf { valid } ?: "-"} " +
                        "native_peak_dbfs=${diagNumber(value = (measurement.mPeak / 100.0).takeIf { valid })} " +
                        "native_rms_dbfs=${diagNumber(value = (measurement.mRms / 100.0).takeIf { valid })}"
                }
            }
            if (result == Visualizer.SUCCESS) {
                onPeak?.invoke(measurement.mPeak)
                return mapOf(
                    "peak" to 10.0.pow(measurement.mPeak / 2000.0),
                    "rms" to 10.0.pow(measurement.mRms / 2000.0),
                )
            }
        } catch (error: RuntimeException) {
            meterWindow.record(revision, now, null)
            if (logNow) {
                diagnostics.event("ERROR", sessionId) {
                    "source=$source visualizer=$identity operation=getMeasurementPeakRms detail=\"${error.message}\""
                }
            }
        }
        return emptyMap()
    }

    private fun logWaveform(
        spectrum: ProbeSpectrum,
    ): Map<String, Double> {
        try {
            val waveform = ByteArray(bytes.size)
            val start = SystemClock.elapsedRealtimeNanos()
            val result = visualizer.getWaveForm(waveform)
            val elapsed = SystemClock.elapsedRealtimeNanos() - start
            val referenceBin = spectrum.referenceBin
            val stats = if (result == Visualizer.SUCCESS) {
                measureVisualizerWaveform(bytes = waveform, bins = spectrum.bassBins, referenceBin = referenceBin)
            } else {
                null
            }
            diagnostics.event("CAPTURE_SAMPLE", sessionId) {
                val prefix = "source=$source visualizer=$identity api=getWaveForm result=$result " +
                    "waveform_start_ns=$start waveform_duration_us=${elapsed / 1_000}"
                if (stats != null) {
                    val magnitudes = spectrum.bassBins
                        .zip(stats.bassMagnitude)
                        .joinToString(",") { (bin, magnitude) ->
                            "${diagNumber(value = bin * spectrum.binSpacingHz)}:${diagNumber(
                                value = magnitude,
                            )}:${diagPcmDbfs(amplitude = magnitude)}"
                        }
                    "$prefix waveform_crc32=${waveform.diagChecksum()} waveform_rms_rel=${diagNumber(
                        value = stats.rms,
                    )} " +
                        "waveform_peak_rel=${diagNumber(
                            value = stats.peak,
                        )} waveform_rms_dbfs=${diagPcmDbfs(amplitude = stats.rms)} " +
                        "waveform_peak_dbfs=${diagPcmDbfs(
                            amplitude = stats.peak,
                        )} waveform_bins_hz_pcm_mag_dbfs=[$magnitudes] " +
                        "waveform_reference_hz=${diagNumber(
                            value = referenceBin?.let { it * spectrum.binSpacingHz },
                        )} " +
                        "waveform_reference_dbfs=${stats.referenceMagnitude?.let(::diagPcmDbfs) ?: "-"}"
                } else {
                    prefix
                }
            }
            if (stats != null) {
                return buildMap {
                    put("rms", stats.rms)
                    put("peak", stats.peak)
                    spectrum.bassBins
                        .zip(stats.bassMagnitude)
                        .forEach { (bin, magnitude) ->
                            put("bin_${diagNumber(value = bin * spectrum.binSpacingHz)}_hz", magnitude)
                        }
                    if (referenceBin != null && stats.referenceMagnitude != null) {
                        put(
                            "reference_${diagNumber(value = referenceBin * spectrum.binSpacingHz)}_hz",
                            stats.referenceMagnitude,
                        )
                    }
                }
            }
        } catch (error: RuntimeException) {
            diagnostics.event("ERROR", sessionId) {
                "source=$source visualizer=$identity operation=getWaveForm detail=\"${error.message}\""
            }
        }
        return emptyMap()
    }

    override fun close() {
        if (!isOpen) return
        logMeterSummary(reason = "capture_end")
        isOpen = false
        try {
            try {
                val result = visualizer.setEnabled(false)
                diagnostics.event("RESOURCE_RELEASE", sessionId) {
                    "resource=visualizer source=$source visualizer=$identity action=disable result=$result"
                }
            } finally {
                visualizer.release()
                released = true
                diagnostics.event("RESOURCE_RELEASE", sessionId) {
                    "resource=visualizer source=$source visualizer=$identity action=released"
                }
            }
        } catch (error: RuntimeException) {
            Log.w(AUDIO_PROBE_TAG, "Visualizer session=$sessionId cleanup failed", error)
            diagnostics.event("ERROR", sessionId) {
                "source=$source visualizer=$identity operation=visualizer_release detail=\"${error.message}\""
            }
        }
    }
}

private fun checkVisualizer(
    operation: String,
    result: Int,
) {
    check(result == Visualizer.SUCCESS) { "Visualizer $operation returned $result." }
}
