package com.developersbreach.bassnoir.audio.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class ReferenceDynamicsProfileTest {

    private val profile = ReferenceDynamicsProfile()

    @Test
    fun requestedGainsFollowTheValidatedProfileAndClampDepth() {
        assertEquals(listOf(20f, 65f, 130f, 250f, 500f, 2500f, 12000f), profile.preEqBands.map { it.cutoffHz })
        val fullDepth = listOf(0f, 6f, 4.5f, 1.8f, 0f, 0f, 0f)
        for ((depth, fraction) in listOf(-1 to 0f, 0 to 0f, 50 to 0.5f, 100 to 1f, 150 to 1f)) {
            profile.preEqBands
                .zip(fullDepth)
                .forEach { (band, fullGain) ->
                    assertEquals(
                        "Depth $depth at ${band.cutoffHz} Hz",
                        fullGain * fraction,
                        profile.gainDb(band, depth),
                        1e-6f,
                    )
                }
        }
    }

    @Test
    fun profileKeepsInputGainAndLimiterDefaults() {
        assertEquals(0f, profile.inputGainDb, 0f)
        assertEquals(
            DynamicsLimiterProfile(
                inUse = true,
                linkGroup = 0,
                attackMs = 1f,
                releaseMs = 80f,
                ratio = 10f,
                thresholdDb = -1f,
                postGainDb = 0f,
            ),
            profile.limiter,
        )
    }
}
