package com.developersbreach.bassnoir.feasibility.probe

import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

internal enum class ToneAmplitude(
    val scale: Double,
) {
    FULL(1.0),
    HALF(0.5),
}

internal const val TEST_TONE_SAMPLE_RATE = 48_000
private const val TEST_TONE_PERIOD = 1024

internal fun makeProbeTestTone(
    amplitude: ToneAmplitude = ToneAmplitude.FULL,
): ShortArray {
    return ShortArray(TEST_TONE_PERIOD * 48) { index ->
        val phase = 2 * PI * (index % TEST_TONE_PERIOD) / TEST_TONE_PERIOD
        // 46.875, 93.75 and 187.5 Hz, with a 937.5 Hz reference. The peak is bounded by 26% of full scale.
        val sample = 0.08 * sin(phase) + 0.09 * sin(2 * phase) +
            0.06 * sin(4 * phase) + 0.03 * sin(20 * phase)
        (sample * Short.MAX_VALUE * amplitude.scale).roundToInt().toShort()
    }
}
