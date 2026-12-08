package com.developersbreach.bassnoir.feasibility.capture

// Frame counters describe delivered PCM, not guaranteed uninterrupted device capture.
internal class CaptureAccounting {

    var frames = 0L
        private set
    var emptyReads = 0L
        private set
    var maxReadGapNs = 0L
        private set
    private var lastDataNs: Long? = null

    fun read(
        samples: Int,
        channels: Int,
        nowNs: Long,
    ) {
        require(samples >= 0 && channels > 0 && samples % channels == 0)
        if (samples == 0) {
            emptyReads++
            return
        }
        lastDataNs?.let {
            maxReadGapNs = maxOf(maxReadGapNs, nowNs - it)
        }
        lastDataNs = nowNs
        frames += samples / channels
    }
}
