package com.developersbreach.bassnoir.feasibility.visualization

import com.developersbreach.bassnoir.audio.session.SpectrumTarget
import com.developersbreach.bassnoir.feasibility.diagnostics.BassMeasurementWindow
import com.developersbreach.bassnoir.feasibility.probe.ToneAmplitude
import com.developersbreach.bassnoir.feasibility.probe.makeProbeTestTone
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ProbeSpectrumTest {

    @Test
    fun decodeUsesSignedPairsAndIgnoresDc() {
        val bytes = ByteArray(1024)
        bytes[0] = -120
        bytes[1] = -7
        bytes[2] = -3
        bytes[3] = 4

        val spectrum = decodeVisualizerFft(bytes = bytes, samplingRateMilliHz = 48_000_000)

        assertEquals(46.875, spectrum.binSpacingHz, 0.0)
        assertEquals(1..5, spectrum.bassBins)
        assertEquals(0f, spectrum.power[0], 0f)
        assertEquals(25f, spectrum.power[1], 0f)
        assertEquals(49f, spectrum.power.last(), 0f)
    }

    @Test
    fun doublingRawFftAmplitudeSurvivesDecodeAndMeasurementWindow() {
        val window = BassMeasurementWindow()
        val fft = ByteArray(1024)
        fft[4] = -32
        val individual = decodeVisualizerFft(bytes = fft, samplingRateMilliHz = 48_000_000)
        fft[4] = -64
        val global = decodeVisualizerFft(bytes = fft, samplingRateMilliHz = 48_000_000)
        val reading = SpectrumReading(individual = individual, global = global)
        window.update(reading, revision = 0, now = 0)
        for (index in 0 until 30) {
            window.update(reading, revision = 0, now = 250L + index * 100)
        }
        val average = window.update(reading, revision = 0, now = 3250)!!

        assertEquals(1024f, individual.power[2], 0f)
        assertEquals(4096f, global.power[2], 0f)
        assertEquals(6.0206f, average.global!!.bins[1].levelDb!! - average.individual!!.bins[1].levelDb!!, 0.001f)
    }

    @Test
    fun matchedPollKeepsBothIndependentFrames() {
        val target = SpectrumTarget(sessionId = 42, compareGlobal = true)
        val individual = ProbeSpectrum(binSpacingHz = 46.875, power = floatArrayOf(0f, 40f, 0f))
        val global = ProbeSpectrum(binSpacingHz = 46.875, power = floatArrayOf(0f, 100f, 0f))

        val pair = selectLiveSpectra(target = target, individual = individual, global = global, pollNanos = 2_000_000)

        assertSame(individual, pair.individual)
        assertSame(global, pair.global)
        assertNull(pair.message)
    }

    @Test
    fun unresolvedBassHasNoMagnitude() {
        val spectrum = decodeVisualizerFft(bytes = ByteArray(128), samplingRateMilliHz = 48_000_000)

        assertTrue(spectrum.bassBins.isEmpty())
    }

    @Test
    fun slowOrMismatchedReadKeepsOnlyTheIndividualFrame() {
        val target = SpectrumTarget(sessionId = 42, compareGlobal = true)
        val audible = ProbeSpectrum(binSpacingHz = 46.875, power = floatArrayOf(0f, 100f))
        val mismatched = audible.copy(binSpacingHz = 43.0)
        val late = selectLiveSpectra(target = target, individual = audible, global = audible, pollNanos = 21_000_000)
        val incompatible = selectLiveSpectra(
            target = target,
            individual = audible,
            global = mismatched,
            pollNanos = 2_000_000,
        )

        assertSame(audible, late.individual)
        assertNull(late.global)
        assertSame(audible, incompatible.individual)
        assertNull(incompatible.global)
    }

    @Test
    fun quietIndividualTapKeepsTheGlobalFrameOnly() {
        val target = SpectrumTarget(sessionId = 42, compareGlobal = true)
        val global = ProbeSpectrum(binSpacingHz = 46.875, power = floatArrayOf(0f, 100f))
        val silent = ProbeSpectrum(binSpacingHz = 46.875, power = floatArrayOf(0f, 0f))

        val reading = selectLiveSpectra(target = target, individual = silent, global = global, pollNanos = 2_000_000)

        assertNull(reading.individual)
        assertSame(global, reading.global)
        assertSame(silent, silent.smoothFrom(global))
    }

    @Test
    fun bassReadoutsAverageRawPowerAndRefreshOncePerSecond() {
        val window = BassMeasurementWindow()
        val quiet = ProbeSpectrum(binSpacingHz = 50.0, power = floatArrayOf(0f, 1f, 4f))
        val loud = ProbeSpectrum(binSpacingHz = 50.0, power = floatArrayOf(0f, 9f, 16f))
        val first = SpectrumReading(individual = quiet, global = loud)
        val second = SpectrumReading(individual = loud, global = quiet)
        window.update(first, revision = 0, now = 0)
        assertNull(window.update(first, revision = 0, now = 250))
        assertNull(window.update(first.copy(individual = null, global = null), revision = 0, now = 3249))

        val published = window.update(second, revision = 0, now = 3250)!!

        assertEquals(listOf(50.0, 100.0), published.individual!!.bins.map { it.frequencyHz })
        assertEquals(relativeDb(power = 5f), published.individual.bins[0].levelDb!!, 0.001f)
        assertEquals(relativeDb(power = 7.5f), published.global!!.levelDb!!, 0.001f)
        assertEquals(2, published.individual.sampleCount)
        assertEquals(3_000L, published.individual.sampleSpanMs)
        assertSame(published, window.update(second, revision = 0, now = 4249))
        val next = window.update(second, revision = 0, now = 4250)!!
        assertEquals(relativeDb(power = 9f), next.individual!!.bins[0].levelDb!!, 0.001f)
    }

    @Test
    fun changingConfigurationDropsOldAveragesAndInFlightFftFrames() {
        val window = BassMeasurementWindow()
        val original = SpectrumReading(individual = ProbeSpectrum(binSpacingHz = 50.0, power = floatArrayOf(0f, 2f)))
        val changed = SpectrumReading(individual = ProbeSpectrum(binSpacingHz = 50.0, power = floatArrayOf(0f, 10f)))
        window.update(original, revision = 0, now = 0)
        window.update(original, revision = 0, now = 250)
        assertEquals(
            relativeDb(power = 2f),
            window
                .update(original, revision = 0, now = 3250)!!
                .individual!!
                .levelDb,
        )

        assertNull(window.update(original, revision = 2, now = 3300))
        assertEquals("processing_revision", window.resetReason)
        assertNull(window.update(changed, revision = 2, now = 3550))
        val updated = window.update(changed, revision = 2, now = 6550)!!
        assertEquals(2L, updated.revision)
        assertEquals(relativeDb(power = 10f), updated.individual!!.levelDb)
    }

    @Test
    fun ownedToneRepeatsExactlyAndLeavesHeadroom() {
        val samples = makeProbeTestTone()
        assertTrue(samples.size % 1024 == 0)
        assertTrue(
            samples
                .take(1024)
                .any { it != 0.toShort() },
        )
        assertTrue(samples.indices.all { samples[it] == samples[it % 1024] })
        assertTrue(
            samples.all {
                abs(it.toInt()) < Short.MAX_VALUE * 0.27
            },
        )
    }

    @Test
    fun halfToneScalesTheSameGeneratedPcmBeforeQuantization() {
        val full = makeProbeTestTone(amplitude = ToneAmplitude.FULL)
        val half = makeProbeTestTone(amplitude = ToneAmplitude.HALF)
        assertEquals(full.size, half.size)
        assertTrue(
            full.indices.all {
                abs(full[it].toInt() - 2 * half[it].toInt()) <= 1
            },
        )

        fun power(
            samples: ShortArray,
        ): Double {
            return samples.sumOf { it.toDouble() * it }
        }
        assertEquals(-6.0206, 10 * log10(power(half) / power(full)), 0.002)
    }

    @Test
    fun generatedControlsKeepTheExactPcmFixture() {
        val indices = listOf(0, 1, 17, 64, 91, 256, 480, 511, 700, 1023)
        val full = makeProbeTestTone()
        val half = makeProbeTestTone(amplitude = ToneAmplitude.HALF)
        assertEquals(49_152, full.size)
        assertEquals(listOf(0, 221, 2536, 6037, 4620, 2621, -1312, -189, -3035, -221), indices.map { full[it].toInt() })
        assertEquals(listOf(0, 110, 1268, 3019, 2310, 1311, -656, -94, -1517, -110), indices.map { half[it].toInt() })
    }

    @Test
    fun eachTapSmoothsItsOwnPowerAndIgnoresAnIncompatibleHistory() {
        val individual = ProbeSpectrum(binSpacingHz = 50.0, power = floatArrayOf(0f, 20f))
        val global = ProbeSpectrum(binSpacingHz = 50.0, power = floatArrayOf(0f, 120f))
        assertEquals(
            11f,
            individual
                .smoothFrom(individual.copy(power = floatArrayOf(0f, 8f)))
                .power[1],
            0f,
        )
        assertEquals(
            60f,
            global
                .smoothFrom(global.copy(power = floatArrayOf(0f, 40f)))
                .power[1],
            0f,
        )
        assertSame(global, global.smoothFrom(individual.copy(binSpacingHz = 48.0)))
    }

    @Test
    fun formatChangeInvalidatesBothHistories() {
        val window = BassMeasurementWindow()
        val old = ProbeSpectrum(binSpacingHz = 46.875, power = floatArrayOf(0f, 4f))
        val next = ProbeSpectrum(binSpacingHz = 50.0, power = floatArrayOf(0f, 16f))
        val first = SpectrumReading(individual = old, global = old)
        val changed = first.copy(global = next)
        window.update(first, 0, 0)
        window.update(first, 0, 250)
        assertEquals(
            2,
            window
                .update(first, 0, 3250)!!
                .individual!!
                .sampleCount,
        )
        assertNull(window.update(changed, 0, 3350))
        assertEquals("fft_format", window.resetReason)
        assertNull(window.update(changed, 0, 3600))
        val result = window.update(changed, 0, 6600)!!
        assertEquals(
            46.875,
            result.individual!!
                .bins
                .single()
                .frequencyHz,
            0.0,
        )
        assertEquals(
            50.0,
            result.global!!
                .bins
                .single()
                .frequencyHz,
            0.0,
        )
        assertEquals(2, result.individual.sampleCount)
        assertEquals(2, result.global.sampleCount)
    }

    @Test
    fun waveformDiagnosticsUseUnsignedPcmAndRecoverKnownToneMagnitude() {
        val tone = intArrayOf(128, 192, 128, 64, 128, 192, 128, 64).map(Int::toByte).toByteArray()
        val stats = measureVisualizerWaveform(bytes = tone, bins = 1..3)

        assertEquals(0.5, stats.peak, 1e-9)
        assertEquals(sqrt(0.125), stats.rms, 1e-9)
        assertEquals(0.0, stats.bassMagnitude[0], 1e-9)
        assertEquals(0.5, stats.bassMagnitude[1], 1e-9)
        assertEquals(0.0, stats.bassMagnitude[2], 1e-9)
    }
}
