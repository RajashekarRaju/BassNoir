package com.developersbreach.bassnoir.feasibility.di

import android.util.Log
import com.developersbreach.bassnoir.feasibility.diagnostics.AutomatedDiagnostics
import com.developersbreach.bassnoir.feasibility.diagnostics.BASS_DIAG_TAG
import com.developersbreach.bassnoir.feasibility.diagnostics.ProbeDiagnostics
import com.developersbreach.bassnoir.feasibility.probe.AndroidAudioProbe
import com.developersbreach.bassnoir.feasibility.probe.AudioProbeBackend
import com.developersbreach.bassnoir.feasibility.probe.AudioProbeController
import com.developersbreach.bassnoir.feasibility.visualization.AudioSpectrumMonitor
import kotlinx.coroutines.CoroutineScope
import org.koin.core.parameter.parametersOf
import org.koin.dsl.module

internal data class DiagnosticInputs(
    val scope: CoroutineScope,
    val debuggable: Boolean,
    val expectedRoute: () -> String,
)

internal class DiagnosticSession(
    val diagnostics: ProbeDiagnostics,
    val spectrum: AudioSpectrumMonitor,
    val audio: AudioProbeController,
    val automation: AutomatedDiagnostics?,
)

internal fun diagnosticsModule() = module {
    factory<AudioProbeBackend> { (diagnostics: ProbeDiagnostics) ->
        AndroidAudioProbe(diagnostics = diagnostics)
    }
    factory { (inputs: DiagnosticInputs) ->
        val diagnostics = if (inputs.debuggable) {
            ProbeDiagnostics(sink = { Log.d(BASS_DIAG_TAG, it) }, expectedRoute = inputs.expectedRoute)
        } else {
            ProbeDiagnostics()
        }
        val spectrum = AudioSpectrumMonitor(diagnostics)
        val audio = AudioProbeController(get { parametersOf(diagnostics) }, diagnostics, spectrum)
        val automation = if (diagnostics.enabled) {
            AutomatedDiagnostics(inputs.scope, audio, spectrum.state, { spectrum.isCapturing }, diagnostics)
        } else {
            null
        }
        DiagnosticSession(diagnostics, spectrum, audio, automation)
    }
}
