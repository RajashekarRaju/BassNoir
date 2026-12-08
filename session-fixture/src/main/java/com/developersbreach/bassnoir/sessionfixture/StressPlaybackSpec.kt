package com.developersbreach.bassnoir.sessionfixture

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.sqrt

internal enum class StressRunWindow(
    val durationMs: Long,
) {
    SINGLE_WINDOW(10_000),
    DEPTH_SEQUENCE(90_000),
}

internal data class StressPlaybackSpec(
    val signal: StressSignal,
    val halfAmplitude: Boolean,
    val window: StressRunWindow,
    val trackGain: Float = 0.05f,
) {

    val scale: Double get() = if (halfAmplitude) 0.5 else 1.0
    val amplitude: String get() = if (halfAmplitude) "HALF" else "FULL"

    init {
        require(trackGain == 0.025f || trackGain == 0.05f)
    }

    fun pcm(): ShortArray {
        return signal.pcm(scale)
    }

    fun describe(
        pcm: ShortArray,
    ): String {
        require(pcm.size == 96000)
        val bytes = ByteBuffer
            .allocate(pcm.size * 2)
            .order(ByteOrder.LITTLE_ENDIAN)
        pcm.forEach {
            bytes.putShort(it)
        }
        val sha = MessageDigest
            .getInstance("SHA-256")
            .digest(bytes.array())
            .joinToString("") {
                "%02x".format(it)
            }
        val channels = (0..1).joinToString(",") { ch ->
            val samples = pcm.filterIndexed { index, _ -> index % 2 == ch }
            val peak = samples.maxOf {
                abs(it.toInt())
            } / 32767.0
            val rms = sqrt(samples.sumOf { (it / 32767.0) * (it / 32767.0) } / samples.size)
            "$ch:$peak:$rms"
        }
        return "signal=$signal pcm_amplitude=$amplitude pcm_scale=$scale rate_hz=48000 channels=2 " +
            "frames=48000 pcm_format=s16le pcm_sha256=$sha channel_peak_rms=[$channels] " +
            "peak_bound=${signal.peakBound * scale} track_gain=$trackGain duration_ms=${window.durationMs} " +
            "window=$window tones=${signal.tonesHzWeights}"
    }
}
