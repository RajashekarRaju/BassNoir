package com.developersbreach.bassnoir.audio.engine

internal data class DynamicsProbeProfile(
    val preEqBands: List<DynamicsBandTarget> = listOf(
        DynamicsBandTarget(20f, 0f),
        DynamicsBandTarget(65f, 1f),
        DynamicsBandTarget(130f, 0.75f),
        DynamicsBandTarget(250f, 0.30f),
        DynamicsBandTarget(500f, 0f),
        DynamicsBandTarget(2_500f, 0f),
        DynamicsBandTarget(12_000f, 0f)
    ),
    val maxBassGainDb: Float = 6f,
    val inputGainDb: Float = 0f,
    val limiter: DynamicsLimiterProfile = DynamicsLimiterProfile()
) {
    fun gainDb(band: DynamicsBandTarget, depth: Int): Float =
        band.gainFraction * maxBassGainDb * depth.coerceIn(0, 100) / 100f
}

internal data class DynamicsBandTarget(val cutoffHz: Float, val gainFraction: Float)

internal data class DynamicsLimiterProfile(
    val inUse: Boolean = true,
    val linkGroup: Int = 0,
    val attackMs: Float = 1f,
    val releaseMs: Float = 80f,
    val ratio: Float = 10f,
    val thresholdDb: Float = -1f,
    val postGainDb: Float = 0f
)
