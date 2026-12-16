package com.developersbreach.bassnoir.audio.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class EffectDepthMappingTest {

    @Test
    fun bassBoostMapsRequestedPercentageToTenthsOfStrength() {
        assertEquals(listOf<Short>(0, 10, 500, 1000), listOf(0, 1, 50, 100).map(::bassBoostStrength))
    }

    @Test
    fun equalizerUsesInclusiveBassBandCentersInMillihertz() {
        assertEquals(listOf(1, 2, 3), equalizerBassBands(centers = listOf(19_999, 20_000, 120_000, 250_000, 250_001)))
        assertEquals(emptyList<Int>(), equalizerBassBands(centers = listOf(10_000, 400_000)))
    }

    @Test
    fun equalizerMapsRequestedPercentageToMillibels() {
        assertEquals(listOf(0, 6, 300, 600), listOf(0, 1, 50, 100).map(::equalizerDepthGainMillibels))
    }
}
