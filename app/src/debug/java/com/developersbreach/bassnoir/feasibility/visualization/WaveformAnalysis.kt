package com.developersbreach.bassnoir.feasibility.visualization

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

internal data class WaveformStats(
    val rms: Double,
    val peak: Double,
    val bassMagnitude: List<Double>,
    val referenceMagnitude: Double? = null,
)

// Visualizer waveform bytes are unsigned, with silence at 128. Values are relative PCM amplitude.
internal fun measureVisualizerWaveform(
    bytes: ByteArray,
    bins: IntRange,
    referenceBin: Int? = null,
): WaveformStats {
    var sumSquares = 0.0
    var peak = 0.0
    val samples = DoubleArray(bytes.size) { index ->
        val sample = ((bytes[index].toInt() and 0xff) - 128) / 128.0
        sumSquares += sample * sample
        peak = maxOf(peak, abs(sample))
        sample
    }

    fun magnitude(
        bin: Int,
    ): Double {
        val omega = 2 * PI * bin / bytes.size
        val cosine = cos(omega)
        var previous = 0.0
        var beforePrevious = 0.0
        for (sample in samples) {
            val next = sample + 2 * cosine * previous - beforePrevious
            beforePrevious = previous
            previous = next
        }
        val scale = if (bin * 2 == bytes.size) 1.0 else 2.0
        return scale * hypot(previous - cosine * beforePrevious, sin(omega) * beforePrevious) / bytes.size
    }
    return WaveformStats(
        rms = sqrt(sumSquares / bytes.size),
        peak = peak,
        bassMagnitude = bins.map(::magnitude),
        referenceMagnitude = referenceBin?.let(::magnitude),
    )
}
