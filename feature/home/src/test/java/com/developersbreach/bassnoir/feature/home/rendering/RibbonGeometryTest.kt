package com.developersbreach.bassnoir.feature.home.rendering

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class RibbonGeometryTest {

    @Test
    fun cachedGeometryMatchesTheV2ArtworkAtEveryAnchorSample() {
        val row = FloatArray(RibbonGeometry.Samples)
        for (energy in listOf(0f, .22f, 1f)) {
            for (index in 0 until RibbonGeometry.Strings) {
                RibbonGeometry.fillRow(index, energy, 65, RibbonGeometry.AnchorPhase, row)
                val p = index / 41f
                for (sample in row.indices) {
                    val u = sample / 195f
                    val reference = 151f + (p - .5f) * (21f + energy * 85f) +
                        energy * (.52f + 65f * .007f) * (
                            40f * sin(u * 8.5f - 1.4f + p * 1.7f) +
                                18f * cos(u * 13f + 1.4f * .65f + p * 3f) +
                                11f * sin(u * 5f + 1.4f * .55f + p * 4f)
                        ) + 1.7f * sin(u * 7f + p)
                    assertEquals(reference, row[sample], .0001f)
                }
            }
        }
    }

    @Test
    fun phaseWrapKeepsEveryPointAndItsDirectionContinuous() {
        val increment = RibbonGeometry.RadiansPerSecond / 60.0
        val beforeWrap = RibbonGeometry.PhasePeriod - increment
        val wrapped = RibbonGeometry.advance(beforeWrap, 1.0 / 60)
        assertEquals(0.0, wrapped, 1e-12)
        val unwrapped = FloatArray(RibbonGeometry.Samples)
        val after = FloatArray(RibbonGeometry.Samples)
        for (row in 0 until RibbonGeometry.Strings) {
            RibbonGeometry.fillRow(row, 1f, 100, RibbonGeometry.PhasePeriod + increment, unwrapped)
            RibbonGeometry.fillRow(row, 1f, 100, RibbonGeometry.advance(wrapped, 1.0 / 60), after)
            assertArrayEquals(unwrapped, after, .0001f)
        }
    }

    @Test
    fun depthBendsAwakenedStringsWhileDormantGeometryIgnoresDepthAndPhase() {
        val natural = FloatArray(RibbonGeometry.Samples)
        val deep = FloatArray(RibbonGeometry.Samples)
        RibbonGeometry.fillRow(20, 1f, 0, 1.4, natural)
        RibbonGeometry.fillRow(20, 1f, 100, 1.4, deep)
        check(
            deep.indices.maxOf {
                abs(deep[it] - natural[it])
            } > 20f,
        )
        RibbonGeometry.fillRow(20, 0f, 0, 1.4, natural)
        RibbonGeometry.fillRow(20, 0f, 100, 15.0, deep)
        assertArrayEquals(natural, deep, 0f)
    }
}
