package com.developersbreach.bassnoir.feasibility.diagnostics

import com.developersbreach.bassnoir.feasibility.probe.DynamicsExperiment
import com.developersbreach.bassnoir.feasibility.visualization.ProbeSpectrum
import com.developersbreach.bassnoir.feasibility.visualization.SpectrumReading
import com.developersbreach.bassnoir.feasibility.visualization.relativeDb
import org.junit.Assert.assertEquals
import org.junit.Test

class AutomatedDiagnosticsTest {
    @Test
    fun scheduleRunsControlsFirstAndAllSixStepsForEachEffectConfiguration() {
        assertEquals(
            listOf(
                DynamicsExperiment.PCM_FULL, DynamicsExperiment.PCM_HALF,
                DynamicsExperiment.ORIGINAL, DynamicsExperiment.REVERSED, DynamicsExperiment.INDIVIDUAL
            ),
            diagnosticExperiments
        )
        val control = listOf(DiagnosticStep(false, 0))
        val effect = listOf(
            DiagnosticStep(false, 0), DiagnosticStep(true, 0), DiagnosticStep(true, 50),
            DiagnosticStep(true, 100), DiagnosticStep(true, 0), DiagnosticStep(false, 0)
        )
        assertEquals(listOf(control, control, effect, effect, effect), diagnosticExperiments.map(::diagnosticSteps))
        assertEquals(120_000L, diagnosticExperiments.sumOf { diagnosticSteps(it).size } * DIAGNOSTIC_STEP_MS)
    }

    @Test
    fun aCompletedWindowIncludesNativeFftReferenceAtItsActualBin() {
        val window = BassMeasurementWindow()
        val power = FloatArray(513).apply {
            this[1] = 1024f
            this[20] = 4096f
        }
        val spectrum = ProbeSpectrum(46.875, power)
        val selected = SpectrumReading(individual = spectrum, global = spectrum)
        window.update(selected, revision = 0, now = 0)
        for (index in 0..29) window.update(selected, revision = 0, now = 250L + index * 100)
        val result = window.update(selected, revision = 0, now = 3250)!!
        val reference = result.individual!!.reference!!

        assertEquals(3250L, result.endedAtMs)
        assertEquals(937.5, reference.frequencyHz, 0.001)
        assertEquals(relativeDb(4096f), reference.levelDb!!, 0.001f)
        assertEquals(result.individual.sampleCount, result.global!!.sampleCount)
    }
}
