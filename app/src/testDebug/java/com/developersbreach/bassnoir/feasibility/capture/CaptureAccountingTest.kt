package com.developersbreach.bassnoir.feasibility.capture

import org.junit.Assert.assertEquals
import org.junit.Test

class CaptureAccountingTest {

    @Test
    fun gapsAndEmptyReadsAreNotSilentSamples() {
        val a = CaptureAccounting()
        a.read(960, 2, 1_000)
        a.read(0, 2, 2_000)
        a.read(960, 2, 8_000)
        assertEquals(960L, a.frames)
        assertEquals(1L, a.emptyReads)
        assertEquals(7_000L, a.maxReadGapNs)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsPartialStereoFrames() {
        CaptureAccounting().read(3, 2, 0)
    }
}
