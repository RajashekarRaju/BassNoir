package com.developersbreach.bassnoir.feasibility.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import com.developersbreach.bassnoir.audio.engine.DynamicsBandReading
import com.developersbreach.bassnoir.audio.engine.DynamicsChannelReading
import com.developersbreach.bassnoir.audio.engine.DynamicsReading
import com.developersbreach.bassnoir.audio.engine.EffectReading
import com.developersbreach.bassnoir.audio.engine.EqualizerBandReading
import com.developersbreach.bassnoir.audio.engine.EqualizerReading
import com.developersbreach.bassnoir.audio.engine.ProbeEffect
import com.developersbreach.bassnoir.audio.engine.ProbeEngine
import com.developersbreach.bassnoir.audio.engine.ReferenceDynamicsProfile
import com.developersbreach.bassnoir.audio.session.ProbeMode
import com.developersbreach.bassnoir.feasibility.probe.AudioProbeBackend
import com.developersbreach.bassnoir.feasibility.probe.AudioProbeController
import com.developersbreach.bassnoir.feasibility.probe.ProbeTone
import com.developersbreach.bassnoir.feasibility.probe.ToneAmplitude
import com.developersbreach.bassnoir.ui.theme.BassNoirTheme

@Preview(name = "home_off", group = "BassBoost", widthDp = 390, heightDp = 844)
@Composable
internal fun BassBoostDormantPreview() {
    ProbePreview()
}

@Preview(name = "home_active", group = "BassBoost", widthDp = 390, heightDp = 844)
@Composable
internal fun BassBoostGlobalPreview() {
    ProbePreview {
        selectMode(ProbeMode.GLOBAL)
        requestEnable()
    }
}

@Preview(name = "home_off", group = "BassBoost external session", widthDp = 390, heightDp = 844)
@Composable
internal fun BassBoostExternalPreview() {
    ProbePreview {
        selectMode(ProbeMode.EXTERNAL)
        setExternalSession("42")
    }
}

@Preview(name = "depth_fixed", group = "BassBoost", widthDp = 390, heightDp = 844)
@Composable
internal fun BassBoostFixedDepthPreview() {
    ProbePreview(adjustable = false) {
        toggleTone()
        requestEnable()
    }
}

@Preview(name = "home_interrupted", group = "BassBoost", widthDp = 390, heightDp = 844)
@Composable
internal fun BassBoostInterruptedPreview() {
    ProbePreview { backend ->
        selectMode(ProbeMode.GLOBAL)
        requestEnable()
        backend.loseControl()
    }
}

@Preview(name = "home_active", group = "Equalizer", widthDp = 390, heightDp = 844)
@Composable
internal fun EqualizerActivePreview() {
    ProbePreview {
        selectEngine(ProbeEngine.EQUALIZER)
        toggleTone()
        requestEnable()
    }
}

@Preview(name = "home_blocked", group = "Equalizer", widthDp = 390, heightDp = 844)
@Composable
internal fun EqualizerBlockedPreview() {
    ProbePreview(adjustable = false) {
        selectEngine(ProbeEngine.EQUALIZER)
        selectMode(ProbeMode.GLOBAL)
        requestEnable()
    }
}

@Preview(name = "home_active", group = "DynamicsProcessing", widthDp = 390, heightDp = 844)
@Composable
internal fun DynamicsProcessingActivePreview() {
    ProbePreview {
        selectEngine(ProbeEngine.DYNAMICS_PROCESSING)
        selectMode(ProbeMode.GLOBAL)
        requestEnable()
    }
}

@Preview(name = "depth_0", group = "DynamicsProcessing", widthDp = 390, heightDp = 844)
@Composable
internal fun DynamicsProcessingNeutralPreview() {
    ProbePreview {
        selectEngine(ProbeEngine.DYNAMICS_PROCESSING)
        toggleTone()
        setDepth(0)
        requestEnable()
    }
}

@Composable
private fun ProbePreview(
    adjustable: Boolean = true,
    setup: AudioProbeController.(PreviewProbeBackend) -> Unit = {},
) {
    val controller = remember {
        val backend = PreviewProbeBackend(adjustable = adjustable)
        AudioProbeController(backend = backend).apply {
            setup(backend)
        }
    }
    BassNoirTheme(darkTheme = true, dynamicColor = false) {
        AudioProbeScreen(controller = controller)
    }
}

private class PreviewProbeBackend(
    private val adjustable: Boolean,
) : AudioProbeBackend {

    private var effect: PreviewEffect? = null

    override fun playTone(
        amplitude: ToneAmplitude,
    ): ProbeTone {
        return object : ProbeTone {

            override val sessionId = 42

            override fun close() {}
        }
    }

    override fun attach(
        engine: ProbeEngine,
        sessionId: Int,
        onChanged: (Boolean) -> Unit,
    ): ProbeEffect {
        return PreviewEffect(engine = engine, adjustable = adjustable, onChanged = onChanged).also { effect = it }
    }

    fun loseControl() {
        effect?.loseControl()
    }
}

private class PreviewEffect(
    private val engine: ProbeEngine,
    private val adjustable: Boolean,
    private val onChanged: (Boolean) -> Unit,
) : ProbeEffect {

    private var enabled = false
    private var controllable = true
    private var depthPercent = 0

    override fun read(): EffectReading {
        return EffectReading(
            enabled = enabled,
            controllable = controllable,
            adjustable = adjustable,
            roundedStrength = if (engine == ProbeEngine.BASS_BOOST && enabled && controllable && adjustable) {
                depthPercent * 10
            } else {
                null
            },
            equalizer = if (engine == ProbeEngine.EQUALIZER) readEqualizer() else null,
            dynamics = if (engine == ProbeEngine.DYNAMICS_PROCESSING) readDynamics() else null,
        )
    }

    override fun enable(
        depth: Int,
    ) {
        setDepth(depth = depth)
        enabled = true
    }

    override fun setDepth(
        depth: Int,
    ) {
        depthPercent = depth
    }

    override fun close() {
        enabled = false
    }

    fun loseControl() {
        controllable = false
        onChanged(true)
    }

    private fun readEqualizer(): EqualizerReading {
        val bassGain = if (enabled) depthPercent * 6 else 0
        val midAndHighBands = listOf(
            EqualizerBandReading(centerMillihertz = 910_000, gainMillibels = 0, bassBand = false),
            EqualizerBandReading(centerMillihertz = 3_600_000, gainMillibels = 0, bassBand = false),
            EqualizerBandReading(centerMillihertz = 14_000_000, gainMillibels = 0, bassBand = false),
        )
        val bassBands = if (adjustable) {
            listOf(
                EqualizerBandReading(centerMillihertz = 60_000, gainMillibels = bassGain, bassBand = true),
                EqualizerBandReading(centerMillihertz = 230_000, gainMillibels = bassGain, bassBand = true),
            )
        } else {
            emptyList()
        }
        return EqualizerReading(gainRangeMillibels = -1500..1500, bands = bassBands + midAndHighBands)
    }

    private fun readDynamics(): DynamicsReading {
        val profile = ReferenceDynamicsProfile()
        val boosting = enabled && depthPercent > 0
        val channel = DynamicsChannelReading(
            inputGainDb = if (boosting) profile.inputGainDb else 0f,
            preEqEnabled = boosting,
            compressionEnabled = false,
            postEqEnabled = false,
            limiterEnabled = boosting && profile.limiter.inUse,
            preEqBands = profile.preEqBands.map { band ->
                DynamicsBandReading(
                    cutoffHz = band.cutoffHz,
                    gainDb = if (boosting) {
                        profile.gainDb(band, depthPercent)
                    } else {
                        0f
                    },
                    enabled = true,
                )
            },
        )
        return DynamicsReading(channels = listOf(channel, channel))
    }
}
