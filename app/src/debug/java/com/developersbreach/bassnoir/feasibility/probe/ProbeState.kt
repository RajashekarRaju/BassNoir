package com.developersbreach.bassnoir.feasibility.probe

import com.developersbreach.bassnoir.audio.engine.EffectReading
import com.developersbreach.bassnoir.audio.engine.ProbeEngine
import com.developersbreach.bassnoir.audio.session.ProbeMode
import com.developersbreach.bassnoir.audio.session.SpectrumTarget

internal enum class DynamicsExperiment(
    val label: String,
    val amplitude: ToneAmplitude = ToneAmplitude.FULL,
    val control: Boolean = false,
) {
    ORIGINAL("Global · original order"),
    REVERSED("Global · reversed order"),
    INDIVIDUAL("Individual session"),
    PCM_FULL("PCM · full", ToneAmplitude.FULL, control = true),
    PCM_HALF("PCM · half", ToneAmplitude.HALF, control = true),
}

internal data class ProbeState(
    val engine: ProbeEngine = ProbeEngine.BASS_BOOST,
    val mode: ProbeMode = ProbeMode.OWNED,
    val requested: Boolean = false,
    val depth: Int = 65,
    val externalSession: String = "",
    val toneSessionId: Int? = null,
    val attemptedSessionId: Int? = null,
    val attached: Boolean = false,
    val reading: EffectReading? = null,
    val enableConfirmed: Boolean = false,
    val message: String? = null,
    val measurementRevision: Long = 0,
    val experiment: DynamicsExperiment = DynamicsExperiment.ORIGINAL,
    val playingAmplitude: ToneAmplitude? = null,
    val externalLabReserved: Boolean = false,
) {

    val selectedSessionId: Int?
        get() =
            when (mode) {
                ProbeMode.OWNED -> toneSessionId
                ProbeMode.EXTERNAL -> externalSession.trim().toIntOrNull()?.takeIf { it > 0 }
                ProbeMode.GLOBAL -> 0
            }

    val comparesOwnedSessionToGlobal: Boolean
        get() = mode == ProbeMode.OWNED && engine == ProbeEngine.DYNAMICS_PROCESSING

    val isPcmControl: Boolean get() = comparesOwnedSessionToGlobal && experiment.control

    val spectrumTarget: SpectrumTarget?
        get() = selectedSessionId?.let {
            SpectrumTarget(sessionId = it, compareGlobal = comparesOwnedSessionToGlobal)
        }

    val awakened: Boolean
        get() = requested && enableConfirmed && reading?.let { it.enabled && it.controllable } == true
}
