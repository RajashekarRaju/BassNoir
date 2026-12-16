package com.developersbreach.bassnoir.feasibility.visualization

// Counts API readings, which may overlap the native history; never counts unique clipped samples.
internal class NativeMeterWindow {

    var revision: Long = -1
        private set
    var maxPeakMb: Int? = null
        private set
    var overScaleReadings = 0
        private set
    var validReadings = 0
        private set
    var unavailableReadings = 0
        private set
    var maxGapMs = 0L
        private set
    private var lastPollMs: Long? = null
    private var lastValidMs: Long? = null

    fun record(
        revision: Long,
        nowMs: Long,
        peakMb: Int?,
    ) {
        if (this.revision != revision) {
            this.revision = revision
            maxPeakMb = null
            overScaleReadings = 0
            validReadings = 0
            unavailableReadings = 0
            maxGapMs = 0
            lastPollMs = null
            lastValidMs = null
        }
        lastPollMs?.let {
            maxGapMs = maxOf(maxGapMs, nowMs - it)
        }
        lastPollMs = nowMs
        if (peakMb == null) {
            unavailableReadings++
            return
        }
        validReadings++
        lastValidMs = nowMs
        maxPeakMb = maxOf(maxPeakMb ?: peakMb, peakMb)
        if (peakMb > 0) overScaleReadings++
    }

    fun isFresh(
        revision: Long,
        nowMs: Long,
        maxAgeMs: Long,
    ): Boolean {
        return revision == this.revision && lastValidMs?.let { nowMs - it in 0..maxAgeMs } == true
    }
}
