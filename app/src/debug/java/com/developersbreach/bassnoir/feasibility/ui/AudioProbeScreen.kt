package com.developersbreach.bassnoir.feasibility.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.developersbreach.bassnoir.audio.engine.DynamicsChannelReading
import com.developersbreach.bassnoir.audio.engine.DynamicsReading
import com.developersbreach.bassnoir.audio.engine.EffectReading
import com.developersbreach.bassnoir.audio.engine.ProbeEngine
import com.developersbreach.bassnoir.audio.session.ProbeMode
import com.developersbreach.bassnoir.audio.session.supports
import com.developersbreach.bassnoir.feasibility.diagnostics.AutomatedDiagnostics
import com.developersbreach.bassnoir.feasibility.probe.AudioProbeController
import com.developersbreach.bassnoir.feasibility.probe.DynamicsExperiment
import com.developersbreach.bassnoir.feasibility.visualization.BASS_HIGH_HZ
import com.developersbreach.bassnoir.feasibility.visualization.BASS_LOW_HZ
import com.developersbreach.bassnoir.feasibility.visualization.SpectrumReading
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.StateFlow

@Composable
internal fun AudioProbeScreen(
    controller: AudioProbeController,
    spectrum: StateFlow<SpectrumReading>? = null,
    diagnostics: AutomatedDiagnostics? = null,
    additionalPanel: @Composable () -> Unit = {},
) {
    val state by controller.state.collectAsState()
    val reading = state.reading
    val run = diagnostics?.status?.collectAsState()?.value
    val running = run?.running == true || state.externalLabReserved
    val view = LocalView.current
    if (running) {
        DisposableEffect(view) {
            val wasKeptOn = view.keepScreenOn
            view.keepScreenOn = true
            onDispose { view.keepScreenOn = wasKeptOn }
        }
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Bass Noir audio probe", style = MaterialTheme.typography.headlineSmall)
            if (diagnostics != null && run != null) {
                AutomatedDiagnosticsPanel(
                    run = run,
                    probe = state,
                    onStart = diagnostics::start,
                    onStop = { diagnostics.cancel() },
                )
            }
            additionalPanel()
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProbeEngine.entries.forEach { engine ->
                    FilterChip(
                        selected = state.engine == engine,
                        onClick = {
                            controller.selectEngine(engine)
                        },
                        enabled = !running,
                        label = {
                            Text(engine.label)
                        },
                    )
                }
            }
            Column {
                ProbeMode.entries
                    .filter {
                        state.engine.supports(it)
                    }.forEach { mode ->
                        FilterChip(
                            selected = state.mode == mode,
                            onClick = {
                                controller.selectMode(mode)
                            },
                            enabled = !running && !state.requested,
                            label = {
                                Text(mode.label)
                            },
                        )
                    }
            }
            if (controller.experimentsEnabled && state.comparesOwnedSessionToGlobal) {
                Text("Diagnostic experiment", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DynamicsExperiment.entries.forEach { experiment ->
                        FilterChip(
                            selected = state.experiment == experiment,
                            onClick = {
                                controller.selectExperiment(experiment)
                            },
                            enabled = !running && state.toneSessionId == null && !state.requested,
                            label = {
                                Text(experiment.label)
                            },
                        )
                    }
                }
                if (state.toneSessionId != null) {
                    Text("Stop the test tone to switch experiments.", style = MaterialTheme.typography.labelMedium)
                }
            }
            when (state.mode) {
                ProbeMode.OWNED -> {
                    OutlinedButton(onClick = controller::toggleTone, enabled = !running) {
                        Text(if (state.toneSessionId == null) "Play test tone" else "Stop test tone")
                    }
                }

                ProbeMode.EXTERNAL -> {
                    OutlinedTextField(
                        value = state.externalSession,
                        onValueChange = controller::setExternalSession,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !running && !state.requested,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        label = {
                            Text("Session ID")
                        },
                        supportingText = {
                            Text("Use a live session ID supplied by a cooperating player.")
                        },
                    )
                }

                ProbeMode.GLOBAL -> {
                    Text("Session 0 uses the deprecated global output mix API.")
                }
            }
            if (state.comparesOwnedSessionToGlobal) {
                Text(
                    when {
                        state.isPcmControl -> {
                            "PCM amplitude control · DynamicsProcessing off"
                        }

                        state.experiment == DynamicsExperiment.INDIVIDUAL -> {
                            "DynamicsProcessing attaches to the app-owned session."
                        }

                        else -> {
                            "DynamicsProcessing attaches to Global Session 0."
                        }
                    },
                )
            }
            Text(
                when {
                    state.awakened -> "Awakened"
                    state.requested -> "Enable requested"
                    else -> "Dormant"
                },
                style = MaterialTheme.typography.titleLarge,
            )
            Button(
                onClick = if (state.requested) controller::disable else controller::requestEnable,
                enabled = !running && !state.isPcmControl,
            ) {
                Text(if (state.requested) "Disable" else "Awaken")
            }
            Text(
                when {
                    reading?.adjustable != false -> "Depth · ${state.depth}%"
                    state.engine == ProbeEngine.EQUALIZER -> "Depth · No usable bass gain"
                    else -> "Depth · Fixed strength"
                },
            )
            Slider(
                value = state.depth.toFloat(),
                onValueChange = {
                    controller.setDepth(it.roundToInt())
                },
                valueRange = 0f..100f,
                steps = 99,
                enabled = !running && reading?.adjustable != false,
            )
            if (spectrum != null) {
                LiveSpectrum(
                    readings = spectrum,
                    target = state.spectrumTarget,
                    measurementRevision = state.measurementRevision,
                )
                if (state.awakened) {
                    ConfiguredBassGain(reading = reading)
                }
            }
            Column {
                val sessionId = state.attemptedSessionId ?: state.toneSessionId
                if (state.comparesOwnedSessionToGlobal) {
                    Text("Effect session: ${state.attemptedSessionId ?: "—"}")
                } else {
                    Text("Session: ${sessionId ?: "—"}")
                }
                Text("Attached: ${status(value = state.attached)}")
                Text("Enabled: ${status(value = reading?.enabled)}")
                Text("Controllable: ${status(value = reading?.controllable)}")
                reading?.roundedStrength?.let {
                    Text("Rounded strength: $it / 1000")
                }
            }
            state.message?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }
            reading?.equalizer?.let { equalizer ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val range = equalizer.gainRangeMillibels
                    Text("Equalizer bands", style = MaterialTheme.typography.titleMedium)
                    Text("Supported gain: ${gainDb(millibels = range.first)} to ${gainDb(millibels = range.last)}")
                    equalizer.bands.forEach { band ->
                        val centerHz = band.centerMillihertz / 1000.0
                        val target = if (band.bassBand) " · Bass band" else ""
                        Text("$centerHz Hz · ${gainDb(millibels = band.gainMillibels)}$target")
                    }
                }
            }
            reading?.dynamics?.let {
                DynamicsDetails(reading = it)
            }
        }
    }
}

@Composable
private fun ConfiguredBassGain(
    reading: EffectReading?,
) {
    val dynamicsBands = reading
        ?.dynamics
        ?.channels
        ?.distinct()
        ?.singleOrNull()
        ?.preEqBands
        ?.filter { it.enabled && it.cutoffHz.toDouble() in BASS_LOW_HZ..BASS_HIGH_HZ }
    val equalizerBands = reading?.equalizer?.bands?.filter { it.bassBand }
    if (!dynamicsBands.isNullOrEmpty()) {
        val gains = dynamicsBands.joinToString(" · ") {
            "${it.cutoffHz} Hz ${formatDb(decibels = it.gainDb.toDouble())}"
        }
        Text("Configured Pre-EQ gain · $gains", style = MaterialTheme.typography.labelMedium)
    } else if (!equalizerBands.isNullOrEmpty()) {
        val gains = equalizerBands.joinToString(" · ") {
            "${it.centerMillihertz / 1000.0} Hz ${gainDb(millibels = it.gainMillibels)}"
        }
        Text("Configured EQ gain · $gains", style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun DynamicsDetails(
    reading: DynamicsReading,
) {
    val shared = reading.channels.distinct().singleOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("DynamicsProcessing", style = MaterialTheme.typography.titleMedium)
        Text("Audio channels: ${reading.channels.size}")
        if (shared != null) {
            DynamicsChannelDetails(channel = shared)
        } else {
            reading.channels.forEachIndexed { index, channel ->
                Text("Channel ${index + 1}", style = MaterialTheme.typography.titleSmall)
                DynamicsChannelDetails(channel = channel)
            }
        }
    }
}

@Composable
private fun DynamicsChannelDetails(
    channel: DynamicsChannelReading,
) {
    Text("Input gain: ${formatDb(decibels = channel.inputGainDb.toDouble())}")
    Text(
        "Pre-EQ ${stageState(
            enabled = channel.preEqEnabled,
        )} · MBC ${stageState(enabled = channel.compressionEnabled)}",
    )
    Text(
        "Post-EQ ${stageState(
            enabled = channel.postEqEnabled,
        )} · Limiter ${stageState(enabled = channel.limiterEnabled)}",
    )
    channel.preEqBands.forEach { band ->
        val inactive = if (band.enabled) "" else " · Off"
        Text("Pre-EQ · ${band.cutoffHz} Hz · ${formatDb(decibels = band.gainDb.toDouble())}$inactive")
    }
}

private fun stageState(
    enabled: Boolean,
): String {
    return if (enabled) "on" else "off"
}

private fun gainDb(
    millibels: Int,
): String {
    return formatDb(decibels = millibels / 100.0)
}

private fun formatDb(
    decibels: Double,
): String {
    return String.format(Locale.getDefault(), "%+.2f dB", decibels)
}

private fun status(
    value: Boolean?,
): String {
    return when (value) {
        true -> "Yes"
        false -> "No"
        null -> "—"
    }
}
