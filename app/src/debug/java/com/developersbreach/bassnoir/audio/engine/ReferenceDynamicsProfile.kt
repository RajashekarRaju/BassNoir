package com.developersbreach.bassnoir.audio.engine

internal data class ReferenceDynamicsProfile(
    val preEqBands: List<DynamicsBandTarget> =
        listOf(
            DynamicsBandTarget(cutoffHz = 20f, gainFraction = 0f),
            DynamicsBandTarget(cutoffHz = 65f, gainFraction = 1f),
            DynamicsBandTarget(cutoffHz = 130f, gainFraction = 0.75f),
            DynamicsBandTarget(cutoffHz = 250f, gainFraction = 0.30f),
            DynamicsBandTarget(cutoffHz = 500f, gainFraction = 0f),
            DynamicsBandTarget(cutoffHz = 2_500f, gainFraction = 0f),
            DynamicsBandTarget(cutoffHz = 12_000f, gainFraction = 0f),
        ),
    val maxBassGainDb: Float = 6f,
    val inputGainDb: Float = 0f,
    val limiter: DynamicsLimiterProfile = DynamicsLimiterProfile(),
) {

    fun gainDb(
        band: DynamicsBandTarget,
        depth: Int,
    ): Float {
        return band.gainFraction * maxBassGainDb * depth.coerceIn(0, 100) / 100f
    }
}

internal data class DynamicsBandTarget(
    val cutoffHz: Float,
    val gainFraction: Float,
)

internal data class DynamicsLimiterProfile(
    val inUse: Boolean = true,
    val linkGroup: Int = 0,
    val attackMs: Float = 1f,
    val releaseMs: Float = 80f,
    val ratio: Float = 10f,
    val thresholdDb: Float = -1f,
    val postGainDb: Float = 0f,
)
