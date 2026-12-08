package com.developersbreach.bassnoir.feasibility.diagnostics

import com.developersbreach.bassnoir.feasibility.visualization.ProbeSpectrum
import com.developersbreach.bassnoir.feasibility.visualization.SpectrumReading
import com.developersbreach.bassnoir.feasibility.visualization.relativeDb

internal const val BASS_WINDOW_MS = 3_000L
private const val REFRESH_MS = 1_000L
private const val SETTLE_MS = 250L

internal data class BassAverages(
    val revision: Long,
    val individual: BassAverage?,
    val global: BassAverage?,
    val endedAtMs: Long,
)

internal data class BassAverage(
    val levelDb: Float?,
    val bins: List<BassBinAverage>,
    val sampleCount: Int,
    val sampleSpanMs: Long,
    val reference: BassBinAverage? = null,
)

internal data class BassBinAverage(
    val frequencyHz: Double,
    val levelDb: Float?,
)

internal class BassMeasurementWindow {

    private val individual = BassPowerHistory()
    private val global = BassPowerHistory()
    private var revision: Long? = null
    private var acceptAfter = 0L
    private var nextRefresh: Long? = null
    private var published: BassAverages? = null
    var resetReason: String? = null
        private set

    fun update(
        reading: SpectrumReading,
        revision: Long,
        now: Long,
    ): BassAverages? {
        resetReason = when {
            this.revision == null -> "capture_start"
            this.revision != revision -> "processing_revision"
            individual.formatChanged(reading.individual) || global.formatChanged(reading.global) -> "fft_format"
            else -> null
        }
        if (resetReason != null) {
            this.revision = revision
            individual.clear()
            global.clear()
            acceptAfter = now + SETTLE_MS
            nextRefresh = null
            published = null
        }
        individual.observeFormat(reading.individual)
        global.observeFormat(reading.global)
        if (now < acceptAfter) return null

        individual.add(reading.individual, now)
        global.add(reading.global, now)
        val expiresBefore = now - BASS_WINDOW_MS
        individual.removeBefore(expiresBefore)
        global.removeBefore(expiresBefore)

        val refreshAt = nextRefresh
        if (refreshAt == null) {
            if (individual.hasSamples || global.hasSamples) nextRefresh = now + BASS_WINDOW_MS
        } else if (now >= refreshAt) {
            published = BassAverages(
                revision = revision,
                individual = individual.average(),
                global = global.average(),
                endedAtMs = now,
            )
            nextRefresh = refreshAt + ((now - refreshAt) / REFRESH_MS + 1) * REFRESH_MS
        }
        return published
    }
}

private class BassPowerHistory {

    private data class Sample(
        val time: Long,
        val power: FloatArray,
        val referencePower: Float?,
    )

    private val samples = ArrayDeque<Sample>()
    private var format: ProbeSpectrum? = null
    val hasSamples: Boolean get() = samples.isNotEmpty()

    fun formatChanged(
        spectrum: ProbeSpectrum?,
    ): Boolean {
        return spectrum != null && format?.sameFormat(spectrum) == false
    }

    fun observeFormat(
        spectrum: ProbeSpectrum?,
    ) {
        if (format == null) format = spectrum
    }

    fun clear() {
        format = null
        samples.clear()
    }

    fun add(
        spectrum: ProbeSpectrum?,
        now: Long,
    ) {
        if (spectrum == null) return
        val bins = spectrum.bassBins
        if (!bins.isEmpty()) {
            samples.addLast(
                Sample(
                    now,
                    FloatArray(bins.count()) { spectrum.power[bins.first + it] },
                    spectrum.referenceBin?.let { spectrum.power[it] },
                ),
            )
        }
    }

    fun removeBefore(
        time: Long,
    ) {
        while (samples.firstOrNull()?.let { it.time < time } == true) samples.removeFirst()
    }

    fun average(): BassAverage? {
        val spectrum = format ?: return null
        val bins = spectrum.bassBins
        if (samples.isEmpty()) return null
        val means = DoubleArray(bins.count())
        for (sample in samples) {
            for (index in means.indices) means[index] += sample.power[index].toDouble()
        }
        for (index in means.indices) means[index] /= samples.size

        return BassAverage(
            levelDb = levelDb(power = means.average()),
            bins = means.mapIndexed { index, power ->
                BassBinAverage(
                    frequencyHz = (bins.first + index) * spectrum.binSpacingHz,
                    levelDb = levelDb(power = power),
                )
            },
            sampleCount = samples.size,
            sampleSpanMs = samples.last().time - samples.first().time,
            reference = spectrum.referenceBin?.let { bin ->
                val levels = samples.mapNotNull { it.referencePower }
                BassBinAverage(
                    frequencyHz = bin * spectrum.binSpacingHz,
                    levelDb = levelDb(power = levels.average()),
                )
            },
        )
    }

    private fun levelDb(
        power: Double,
    ): Float? {
        return power.takeIf { it > 0 }?.let {
            relativeDb(power = it.toFloat())
        }
    }
}
