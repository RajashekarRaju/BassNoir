package com.developersbreach.bassnoir.feature.home.rendering

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Normalized v2 artwork. Factoring out each X term keeps trigonometry out of the point loop. */
internal object RibbonGeometry {

    const val Strings = 42
    const val Samples = 196
    const val ReferenceHeight = 352f
    const val AnchorPhase = 1.4
    const val PhasePeriod = 40.0 * PI
    const val RadiansPerSecond = .65

    private val waveOneSin = FloatArray(Samples) {
        40f * sin(fraction(sample = it) * 8.5f)
    }
    private val waveOneCos = FloatArray(Samples) {
        40f * cos(fraction(sample = it) * 8.5f)
    }
    private val waveTwoSin = FloatArray(Samples) {
        18f * sin(fraction(sample = it) * 13f)
    }
    private val waveTwoCos = FloatArray(Samples) {
        18f * cos(fraction(sample = it) * 13f)
    }
    private val waveThreeSin = FloatArray(Samples) {
        11f * sin(fraction(sample = it) * 5f)
    }
    private val waveThreeCos = FloatArray(Samples) {
        11f * cos(fraction(sample = it) * 5f)
    }
    private val restingSin = FloatArray(Samples) {
        1.7f * sin(fraction(sample = it) * 7f)
    }
    private val restingCos = FloatArray(Samples) {
        1.7f * cos(fraction(sample = it) * 7f)
    }
    private val rowSine = FloatArray(Strings) {
        sin(it / (Strings - 1f))
    }
    private val rowCosine = FloatArray(Strings) {
        cos(it / (Strings - 1f))
    }

    fun fraction(
        sample: Int,
    ): Float {
        return sample / (Samples - 1f)
    }

    fun fillRow(
        row: Int,
        energy: Float,
        depth: Int,
        phase: Double,
        y: FloatArray,
    ) {
        val p = row / (Strings - 1f)
        val center = 151f + (p - .5f) * (21f + energy * 85f)
        val amplitude = energy * (.52f + depth * .007f)
        val first = -phase + p * 1.7
        val second = phase * .65 + p * 3.0
        val third = phase * .55 + p * 4.0
        val firstSin = sin(first).toFloat()
        val firstCos = cos(first).toFloat()
        val secondSin = sin(second).toFloat()
        val secondCos = cos(second).toFloat()
        val thirdSin = sin(third).toFloat()
        val thirdCos = cos(third).toFloat()
        val baseSin = rowSine[row]
        val baseCos = rowCosine[row]
        for (sample in y.indices) {
            val wave = waveOneSin[sample] * firstCos + waveOneCos[sample] * firstSin +
                waveTwoCos[sample] * secondCos - waveTwoSin[sample] * secondSin +
                waveThreeSin[sample] * thirdCos + waveThreeCos[sample] * thirdSin
            val rest = restingSin[sample] * baseCos + restingCos[sample] * baseSin
            y[sample] = center + amplitude * wave + rest
        }
    }

    fun advance(
        phase: Double,
        seconds: Double,
    ): Double {
        return (phase + seconds * RadiansPerSecond) % PhasePeriod
    }
}
