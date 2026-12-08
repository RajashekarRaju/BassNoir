package com.developersbreach.bassnoir.feasibility.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.developersbreach.bassnoir.feasibility.diagnostics.AutomatedDiagnosticStatus
import com.developersbreach.bassnoir.feasibility.diagnostics.DIAGNOSTIC_STEP_MS
import com.developersbreach.bassnoir.feasibility.diagnostics.diagnosticExperiments
import com.developersbreach.bassnoir.feasibility.diagnostics.diagnosticSteps
import com.developersbreach.bassnoir.feasibility.probe.ProbeState

@Composable
internal fun AutomatedDiagnosticsPanel(
    run: AutomatedDiagnosticStatus,
    probe: ProbeState,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Automated diagnostics", style = MaterialTheme.typography.titleMedium)
        run.route?.let {
            val label = if (it.startsWith("expected:")) {
                "Expected output route"
            } else {
                "Output route"
            }
            Text("$label · ${routeLabel(route = it)}", style = MaterialTheme.typography.labelMedium)
        }
        if (run.running) {
            Text(run.experiment?.label ?: "Preparing diagnostics")
            if (run.step > 0) {
                val effect = when {
                    probe.awakened -> "Awakened"
                    probe.requested -> "Waiting for effect"
                    else -> "Dormant"
                }
                Text("Step ${run.step} · $effect · Depth ${probe.depth}%")
            }
            Text(
                run.remainingMs?.let { "${(it + 999) / 1000} s remaining" }
                    ?: "Preparing capture and measurement window…",
            )
            LinearProgressIndicator(progress = { run.progress }, modifier = Modifier.fillMaxWidth())
            OutlinedButton(onClick = onStop, modifier = Modifier.fillMaxWidth()) {
                Text("Stop diagnostics")
            }
        } else {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    diagnosticExperiments.forEach { experiment ->
                        val seconds = diagnosticSteps(experiment = experiment).size * DIAGNOSTIC_STEP_MS / 1000
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(experiment.label, Modifier.weight(1f))
                            Text("$seconds seconds", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    HorizontalDivider()
                    Text("Estimated duration · 2–3 minutes", style = MaterialTheme.typography.labelMedium)
                }
            }
            val available = !probe.externalLabReserved && !probe.requested && probe.toneSessionId == null
            Button(onClick = onStart, enabled = available, modifier = Modifier.fillMaxWidth()) {
                Text("Run all diagnostics")
            }
            if (!available) {
                Text("Return to Dormant and stop the test tone first.", style = MaterialTheme.typography.labelMedium)
            }
            run.message?.let {
                Text(it, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

private fun routeLabel(
    route: String,
): String {
    return when {
        ',' in route -> "Multiple outputs"

        else -> deviceLabel(
            kind = route
                .substringAfter(':')
                .substringBefore(':'),
        )
    }
}

private fun deviceLabel(
    kind: String,
): String {
    return when (kind) {
        "speaker" -> "Phone speaker"
        "earpiece" -> "Phone earpiece"
        "bluetooth_a2dp", "bluetooth_sco", "ble_headset", "ble_speaker", "ble_broadcast" -> "Bluetooth"
        "wired" -> "Wired audio"
        "usb" -> "USB audio"
        else -> "Other audio output"
    }
}
