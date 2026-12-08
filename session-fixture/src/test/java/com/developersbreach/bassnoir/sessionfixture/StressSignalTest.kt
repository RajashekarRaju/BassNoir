package com.developersbreach.bassnoir.sessionfixture

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StressSignalTest {

    @Test
    fun placementWhitelistCannotSelectHighAmplitudeSignals() {
        assertEquals(
            setOf("BASS_50", "MID_1000", "QUIET_UNEQUAL_STEREO", "QUIET_BASS_MID"),
            QUIET_PLACEMENT_SIGNALS.map { it.name }.toSet(),
        )
        assertTrue(QUIET_PLACEMENT_SIGNALS.all { it.peakBound <= .20 })
        assertFalse(StressSignal.NEAR_FULL_MID in QUIET_PLACEMENT_SIGNALS)
    }

    @Test
    fun deterministicPcmNeverClipsOrWraps() {
        StressSignal.entries.forEach { signal ->
            val pcm = signal.pcm()
            assertArrayEquals(pcm, signal.pcm())
            assertEquals(96000, pcm.size)
            assertTrue(
                pcm.maxOf {
                    abs(it.toInt())
                } <= ceil(signal.peakBound * 32767).toInt(),
            )
            assertTrue(pcm.any { it != 0.toShort() })
        }
    }

    @Test
    fun bassContentAndHeadroomAreIndependent() {
        val quiet = StressSignal.BASS_HEADROOM.pcm()
        val loud = StressSignal.BASS_NEAR_FULL.pcm()
        assertEquals(0.98 / 0.2, rms(pcm = loud) / rms(pcm = quiet), 0.001)
        assertEquals(0.98 / sqrt(2.0), rms(pcm = StressSignal.LOW_BASS_HIGH_PEAK.pcm()), 0.0001)
    }

    @Test
    fun unequalStereoAndBurstSilenceRemainDistinct() {
        val stereo = StressSignal.UNEQUAL_STEREO.pcm()
        val left = stereo.filterIndexed { i, _ -> i % 2 == 0 }.toShortArray()
        val right = stereo.filterIndexed { i, _ -> i % 2 == 1 }.toShortArray()
        assertEquals(10.0, rms(pcm = left) / rms(pcm = right), 0.01)
        val burst = StressSignal.TRANSIENT_BURST.pcm()
        assertTrue((480 until 12000).all { burst[it * 2] == 0.toShort() })
    }

    @Test
    fun independentlyProjectedToneAmplitudesMatchSpecifications() {
        fun amplitude(
            pcm: ShortArray,
            hz: Int,
            channel: Int,
        ): Double {
            var real = 0.0
            var imaginary = 0.0
            repeat(48000) { frame ->
                val sample = pcm[frame * 2 + channel] / 32767.0
                val phase = 2 * PI * hz * frame / 48000
                real += sample * cos(phase)
                imaginary += sample * sin(phase)
            }
            return 2 * hypot(real, imaginary) / 48000
        }
        val mix = StressSignal.MULTITONE.pcm()
        for ((hz, weight) in listOf(50 to 0.4, 125 to 0.3, 1000 to 0.3)) {
            assertEquals(0.8 * weight, amplitude(mix, hz, 0), 0.0001)
        }
        assertEquals(0.0, amplitude(mix, 500, 0), 0.0001)
        val stereo = StressSignal.UNEQUAL_STEREO.pcm()
        assertEquals(0.98, amplitude(stereo, 50, 0), 0.0001)
        assertEquals(0.098, amplitude(stereo, 1000, 1), 0.0001)
        val quiet = StressSignal.QUIET_UNEQUAL_STEREO.pcm()
        assertEquals(0.2, amplitude(quiet, 50, 0), 0.0001)
        assertEquals(0.02, amplitude(quiet, 1000, 1), 0.0001)
        assertEquals(0.0, amplitude(quiet, 50, 1), 0.0001)
        assertEquals(0.0, amplitude(quiet, 1000, 0), 0.0001)
        val control = StressSignal.QUIET_BASS_MID.pcm()
        assertEquals(0.1, amplitude(control, 50, 0), 0.0001)
        assertEquals(0.1, amplitude(control, 1000, 0), 0.0001)
    }

    @Test
    fun halfSelectionAndMetadataDescribeActualGeneratedPcm() {
        for (signal in StressSignal.entries) {
            val full = StressPlaybackSpec(
                signal = signal,
                halfAmplitude = false,
                window = StressRunWindow.SINGLE_WINDOW,
            )
            val half = StressPlaybackSpec(
                signal = signal,
                halfAmplitude = true,
                window = StressRunWindow.DEPTH_SEQUENCE,
            )
            assertEquals(2.0, rms(pcm = full.pcm()) / rms(pcm = half.pcm()), 0.002)
            val metadata = half.describe(half.pcm())
            assertTrue(metadata.contains("pcm_amplitude=HALF pcm_scale=0.5"))
            assertTrue(metadata.contains("duration_ms=90000"))
            assertTrue(metadata.contains("peak_bound=${signal.peakBound / 2}"))
        }
        assertEquals(listOf(25 to 1.0), StressSignal.SUB_BASS_25_HIGH_PEAK.tonesHzWeights)
        assertEquals(listOf(80 to 1.0), StressSignal.LOW_BASS_HIGH_PEAK.tonesHzWeights)
        assertEquals(10000, StressRunWindow.SINGLE_WINDOW.durationMs.toInt())
    }

    private fun rms(
        pcm: ShortArray,
    ): Double {
        return sqrt(
            pcm.sumOf {
                (it / 32767.0).pow(2)
            } / pcm.size,
        )
    }
}
