package com.developersbreach.bassnoir.sessionfixture

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal val QUIET_PLACEMENT_SIGNALS = setOf(
    StressSignal.BASS_50,
    StressSignal.MID_1000,
    StressSignal.QUIET_UNEQUAL_STEREO,
    StressSignal.QUIET_BASS_MID,
)

// One second, stereo PCM16 at 48 kHz. Coefficients have a proven sum-of-amplitudes bound.
internal enum class StressSignal(
    val peakBound: Double,
    val tonesHzWeights: List<Pair<Int, Double>>,
) {
    BASS_50(0.2, listOf(50 to 1.0)),
    MID_1000(0.2, listOf(1000 to 1.0)),
    QUIET_UNEQUAL_STEREO(0.2, listOf(50 to 1.0)),
    QUIET_BASS_MID(0.2, listOf(50 to 0.5, 1000 to 0.5)),
    MULTITONE(0.8, listOf(50 to 0.4, 125 to 0.3, 1000 to 0.3)),
    NEAR_FULL_MID(0.98, listOf(1000 to 1.0)),
    SUB_BASS_25_HIGH_PEAK(0.98, listOf(25 to 1.0)),
    LOW_BASS_HIGH_PEAK(0.98, listOf(80 to 1.0)),
    BASS_HEADROOM(0.2, listOf(50 to 0.6, 100 to 0.4)),
    BASS_NEAR_FULL(0.98, listOf(50 to 0.6, 100 to 0.4)),
    TRANSIENT_BURST(0.98, listOf(50 to 0.6, 1000 to 0.4)),
    SUSTAINED_BASS(0.8, listOf(50 to 1.0)),
    UNEQUAL_STEREO(0.98, listOf(50 to 1.0)),
    ;

    fun pcm(
        scale: Double = 1.0,
    ): ShortArray {
        require(scale == 1.0 || scale == 0.5)
        require(
            tonesHzWeights.sumOf {
                abs(it.second)
            } <= 1.0,
        )
        return ShortArray(48_000 * 2) { sample ->
            val frame = sample / 2
            val channel = sample % 2
            val envelope = if (this == TRANSIENT_BURST) {
                val phase = frame % 12_000
                if (phase < 480) {
                    0.5 - 0.5 * cos(2 * PI * phase / 479)
                } else {
                    0.0
                }
            } else {
                1.0
            }
            val value = if ((this == UNEQUAL_STEREO || this == QUIET_UNEQUAL_STEREO) && channel == 1) {
                0.1 * sin(2 * PI * 1000 * frame / 48_000)
            } else {
                tonesHzWeights.sumOf { (hz, weight) ->
                    weight * sin(2 * PI * hz * frame / 48_000)
                }
            }
            val scaled = value * peakBound * envelope * scale
            check(abs(scaled) <= 1.0)
            (scaled * Short.MAX_VALUE).roundToInt().toShort()
        }
    }
}
