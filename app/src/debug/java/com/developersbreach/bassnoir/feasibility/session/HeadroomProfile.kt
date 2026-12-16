package com.developersbreach.bassnoir.feasibility.session

// Experimental gain staging only. Never changes ReferenceDynamicsProfile or the default.
internal enum class HeadroomProfile(
    val attenuationAt100Db: Float,
) {
    REFERENCE(0f),
    PARTIAL_MINUS_3(-3f),
    FULL_MINUS_6(-6f),
    ;

    fun inputGainDb(
        depth: Int,
    ): Float {
        return attenuationAt100Db * depth.coerceIn(0, 100) / 100f
    }
}
