package com.developersbreach.bassnoir.audio.engine

// Sequential native commands are deliberately phased across ALL channels. They are not atomic.
internal fun applyDepthGainTransition(
    channels: Int,
    previousDepth: Int?,
    depth: Int,
    inputGain: (Int) -> Float,
    writeInput: (Int, Float) -> Unit,
    writeEq: (Int, Int) -> Unit,
    writeLimiter: (Int, Boolean) -> Unit,
    verifyPhase: (String) -> Unit = {},
) {
    val next = depth.coerceIn(0, 100)
    val gain = inputGain(next)
    require(gain.isFinite() && gain <= 0f)
    val oldGain = previousDepth?.let(inputGain) ?: 0f
    if (gain <= oldGain) {
        repeat(channels) {
            writeInput(it, gain)
        }
        verifyPhase("attenuation_before_eq")
        repeat(channels) {
            writeLimiter(it, next > 0)
        }
        repeat(channels) {
            writeEq(it, next)
        }
        verifyPhase("eq_after_attenuation")
    } else {
        repeat(channels) {
            writeEq(it, next)
        }
        verifyPhase("eq_before_gain_recovery")
        repeat(channels) {
            writeInput(it, gain)
        }
        repeat(channels) {
            writeLimiter(it, next > 0)
        }
        verifyPhase("gain_recovered")
    }
}
