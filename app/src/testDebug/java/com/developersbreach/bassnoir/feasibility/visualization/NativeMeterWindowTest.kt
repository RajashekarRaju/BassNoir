package com.developersbreach.bassnoir.feasibility.visualization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeMeterWindowTest {

    @Test
    fun aggregatesReadingsWithUnavailableGapsAndRevisionReset() {
        val meter = NativeMeterWindow()
        meter.record(1, 0, -100)
        meter.record(1, 65, 175)
        meter.record(1, 130, null)
        meter.record(1, 300, 0)
        assertEquals(175, meter.maxPeakMb)
        assertEquals(1, meter.overScaleReadings)
        assertEquals(3, meter.validReadings)
        assertEquals(1, meter.unavailableReadings)
        assertEquals(170L, meter.maxGapMs)
        assertFalse(meter.isFresh(2, 301, 100))
        assertFalse(meter.isFresh(1, 500, 100))
        assertTrue(meter.isFresh(1, 350, 100))
        meter.record(2, 600, null)
        assertNull(meter.maxPeakMb)
        assertEquals(0, meter.validReadings)
        assertFalse(meter.isFresh(2, 600, 100))
    }
}
