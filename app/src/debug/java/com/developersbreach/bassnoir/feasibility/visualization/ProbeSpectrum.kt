package com.developersbreach.bassnoir.feasibility.visualization

import com.developersbreach.bassnoir.audio.session.SpectrumTarget
import com.developersbreach.bassnoir.feasibility.diagnostics.BassAverages
import com.developersbreach.bassnoir.feasibility.diagnostics.DiagnosticCaptureSample
import kotlin.math.ceil
import kotlin.math.log10
import kotlin.math.round

internal const val BASS_LOW_HZ = 20.0
internal const val BASS_HIGH_HZ = 250.0
internal const val REFERENCE_TONE_HZ = 937.5
private const val FFT_REFERENCE_POWER = 2.0 * 128 * 128
private const val MAX_PAIR_POLL_NANOS = 20_000_000L
private const val LIVE_POWER_WEIGHT = 0.25f

internal data class SpectrumReading(
    val target: SpectrumTarget? = null,
    val individual: ProbeSpectrum? = null,
    val global: ProbeSpectrum? = null,
    val message: String? = null,
    val bassAverages: BassAverages? = null,
    val measurementRevision: Long? = null,
    val diagnosticSample: DiagnosticCaptureSample? = null,
)

internal data class ProbeSpectrum(
    val binSpacingHz: Double,
    val power: FloatArray,
) {

    val hasSignal: Boolean get() = power.any { it > 0 }
    val referenceBin: Int?
        get() =
            round(REFERENCE_TONE_HZ / binSpacingHz)
                .toInt()
                .takeIf { it in 1..power.lastIndex }

    val bassBins: IntRange
        get() {
            val first = ceil(BASS_LOW_HZ / binSpacingHz).toInt().coerceAtLeast(1)
            val last = (BASS_HIGH_HZ / binSpacingHz).toInt().coerceAtMost(power.lastIndex)
            return first..last
        }

    fun sameFormat(
        other: ProbeSpectrum,
    ): Boolean {
        return binSpacingHz == other.binSpacingHz && power.size == other.power.size
    }
}

internal fun relativeDb(
    power: Float,
): Float {
    return (
        10.0 * log10(power / FFT_REFERENCE_POWER)
    ).toFloat()
}

internal fun decodeVisualizerFft(
    bytes: ByteArray,
    samplingRateMilliHz: Int,
): ProbeSpectrum {
    require(bytes.size >= 2 && bytes.size % 2 == 0 && samplingRateMilliHz > 0)
    val nyquist = bytes.size / 2
    val power = FloatArray(nyquist + 1)
    // DC is intentionally omitted. Android packs Nyquist into the second byte.
    power[nyquist] = (bytes[1] * bytes[1]).toFloat()
    for (bin in 1 until nyquist) {
        val real = bytes[2 * bin].toInt()
        val imaginary = bytes[2 * bin + 1].toInt()
        power[bin] = (real * real + imaginary * imaginary).toFloat()
    }
    return ProbeSpectrum(binSpacingHz = samplingRateMilliHz / 1000.0 / bytes.size, power = power)
}

internal fun ProbeSpectrum.smoothFrom(
    previous: ProbeSpectrum?,
): ProbeSpectrum {
    if (previous == null || !sameFormat(previous) || !hasSignal) {
        return this
    }
    return copy(
        power = FloatArray(power.size) { index ->
            LIVE_POWER_WEIGHT * power[index] + (1f - LIVE_POWER_WEIGHT) * previous.power[index]
        },
    )
}

// The polling span bounds the two API calls. It says nothing about the audio windows'
// alignment or about the placement of the mix tap relative to the effect.
internal fun selectLiveSpectra(
    target: SpectrumTarget,
    individual: ProbeSpectrum?,
    global: ProbeSpectrum?,
    pollNanos: Long,
): SpectrumReading {
    if (!target.compareGlobal) {
        return SpectrumReading(target = target, individual = individual, global = global)
    }

    val unavailable = when {
        individual == null || global == null -> "One spectrum tap is unavailable or waiting for audio."
        !individual.hasSignal || !global.hasSignal -> "Waiting for signal at both spectrum taps."
        !individual.sameFormat(global) -> "The two taps reported different FFT resolutions."
        pollNanos > MAX_PAIR_POLL_NANOS -> "The spectrum reads were too far apart."
        else -> return SpectrumReading(target = target, individual = individual, global = global)
    }
    return if (individual?.hasSignal == true || (global?.hasSignal != true && individual != null)) {
        SpectrumReading(target = target, individual = individual, message = unavailable)
    } else {
        SpectrumReading(target = target, global = global, message = unavailable)
    }
}
