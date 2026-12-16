package com.developersbreach.bassnoir.audio.engine

internal enum class ProbeEngine(
    val label: String,
) {
    BASS_BOOST("BassBoost"),
    EQUALIZER("Equalizer"),
    DYNAMICS_PROCESSING("DynamicsProcessing"),
}

internal interface ProbeEffect : AutoCloseable {
    fun read(): EffectReading

    fun enable(
        depth: Int,
    )

    fun setDepth(
        depth: Int,
    )

    fun closeAndVerifyRestoration(): Boolean {
        close()
        return false
    }
}

internal data class EffectReading(
    val enabled: Boolean,
    val controllable: Boolean,
    val adjustable: Boolean,
    val roundedStrength: Int? = null,
    val equalizer: EqualizerReading? = null,
    val dynamics: DynamicsReading? = null,
)

internal data class EqualizerReading(
    val gainRangeMillibels: IntRange,
    val bands: List<EqualizerBandReading>,
)

internal data class EqualizerBandReading(
    val centerMillihertz: Int,
    val gainMillibels: Int,
    val bassBand: Boolean,
)

internal data class DynamicsReading(
    val channels: List<DynamicsChannelReading>,
    val discrepancies: List<List<String>>? = null,
    val requestedDiagnostics: String? = null,
    val actualDiagnostics: List<String> = emptyList(),
)

internal data class DynamicsChannelReading(
    val inputGainDb: Float,
    val preEqEnabled: Boolean,
    val compressionEnabled: Boolean,
    val postEqEnabled: Boolean,
    val limiterEnabled: Boolean,
    val preEqBands: List<DynamicsBandReading>,
)

internal data class DynamicsBandReading(
    val cutoffHz: Float,
    val gainDb: Float,
    val enabled: Boolean,
)
