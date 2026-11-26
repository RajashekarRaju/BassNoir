package com.developersbreach.bassnoir.feasibility.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.DynamicsProcessing
import android.os.SystemClock
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.developersbreach.bassnoir.audio.engine.DynamicsProbeProfile
import com.developersbreach.bassnoir.audio.engine.DynamicsProcessingProbe
import com.developersbreach.bassnoir.audio.engine.initialConfig
import com.developersbreach.bassnoir.audio.session.SpectrumTarget
import com.developersbreach.bassnoir.feasibility.diagnostics.BASS_DIAG_TAG
import com.developersbreach.bassnoir.feasibility.diagnostics.ProbeDiagnostics
import com.developersbreach.bassnoir.feasibility.diagnostics.describe
import com.developersbreach.bassnoir.feasibility.probe.AudioProbeController
import com.developersbreach.bassnoir.feasibility.session.ExternalAttachment
import com.developersbreach.bassnoir.feasibility.session.FixtureConsentClient
import com.developersbreach.bassnoir.feasibility.session.SessionAnnouncement
import com.developersbreach.bassnoir.feasibility.session.FixtureLease
import com.developersbreach.bassnoir.feasibility.visualization.AudioSpectrumMonitor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal class ExternalAttachmentRuntime(
    private val context: Context,
    probe: AudioProbeController,
    private val scope: CoroutineScope,
    val expectedRoute: () -> String
) {
    private val consent = FixtureConsentClient(context)
    private val profile = DynamicsProbeProfile()
    private var capture: Job? = null
    private var loggingId: String? = null
    private val diagnostics = ProbeDiagnostics(sink = { message ->
        loggingId?.let { Log.d(BASS_DIAG_TAG, "$message external_run_id=$it") }
    }, expectedRoute = expectedRoute)

    val monitor = AudioSpectrumMonitor(diagnostics)
    val attachment = ExternalAttachment(
        reserve = probe::reserveExternalLab, unlock = probe::releaseExternalLab,
        attach = { session, changed ->
            check(session > 0)
            diagnostics.event("EFFECT_INIT", session) { "action=attach_attempt priority=${Int.MIN_VALUE}" }
            val effect = DynamicsProcessing(Int.MIN_VALUE, session, profile.initialConfig())
            try {
                diagnostics.event("EFFECT_INIT", session) {
                    val descriptor = effect.descriptor
                    "action=attached native_effect_id=${effect.id} implementation_uuid=${descriptor.uuid} " +
                        "type_uuid=${descriptor.type} connect_mode=${descriptor.connectMode} " +
                        "control=${effect.hasControl()} enabled=${effect.enabled}"
                }
                DynamicsProcessingProbe(effect, session, profile, diagnostics::event, changed)
            } catch (error: RuntimeException) {
                try {
                    effect.release()
                } catch (cleanup: RuntimeException) {
                    error.addSuppressed(cleanup)
                }
                throw error
            }
        },
        log = { event, id, details ->
            Log.d(BASS_DIAG_TAG, "event=$event ts_ms=${System.currentTimeMillis()} external_run_id=$id $details")
        },
        route = expectedRoute, elapsed = SystemClock::elapsedRealtime,
        stopCapture = { done ->
            val job = capture
            if (job == null) {
                loggingId = null
                done(true)
            } else {
                job.invokeOnCompletion { cause ->
                    capture = null
                    loggingId = null
                    done(cause == null || cause is CancellationException)
                }
                job.cancel()
            }
        }
    )

    private val meterState = attachment.state.map { it.labProbe }
        .stateIn(scope, SharingStarted.Eagerly, attachment.state.value.labProbe)

    init {
        diagnostics.state = { attachment.state.value.labProbe }
    }

    fun beginCapture(id: String) {
        val state = attachment.state.value
        if (state.runId != id || state.finishing || capture != null) return
        loggingId = id
        capture = scope.launch { monitor.capture(SpectrumTarget(0, compareGlobal = false), meterState) }
    }

    suspend fun confirm(candidate: SessionAnnouncement): FixtureLease? = try {
        consent.confirm(candidate)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: RuntimeException) {
        null
    }

    fun measureAllowed(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun launch(action: suspend () -> Unit): Job = scope.launch { action() }
}

@Composable
internal fun ExternalAttachmentPanel(runtime: ExternalAttachmentRuntime, granted: Boolean) {
    val attachment = runtime.attachment
    val state by attachment.state.collectAsState()
    val spectrum by runtime.monitor.state.collectAsState()
    var localPermission by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    val permission = granted || localPermission || runtime.measureAllowed()
    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        localPermission = it
    }
    val candidate = state.candidate
    val lease = state.lease
    val run = state.runId
    val probe = state.labProbe
    val average = spectrum.bassAverages?.takeIf { it.revision == probe.measurementRevision }?.global
    val settled = (average?.sampleSpanMs ?: 0) >= 2_500
    LaunchedEffect(run, permission) {
        if (run == null || !permission) return@LaunchedEffect
        runtime.beginCapture(run)
    }
    LaunchedEffect(run) {
        if (run == null || candidate == null) return@LaunchedEffect
        val route = runtime.expectedRoute()
        while (true) {
            delay(350)
            if (route != runtime.expectedRoute()) {
                attachment.observationEnded("route_changed")
                return@LaunchedEffect
            }
            attachment.verify(runtime.confirm(candidate))
        }
    }

    HorizontalDivider()
    Text("External DynamicsProcessing", style = MaterialTheme.typography.titleMedium)
    Text(candidate?.let { "Fixture session ${it.sessionId} · verified delivery sender" } ?: "Awaiting a fixture announcement")
    Text(when {
        lease == null -> "Fixture consent and user authorization required"
        !state.isolatedChainConfirmed -> "Authorized · native effect chain check pending"
        else -> "Authorized · isolated chain confirmed"
    })
    if (!permission) {
        OutlinedButton(onClick = { permissionRequest.launch(Manifest.permission.RECORD_AUDIO) }) { Text("Allow spectrum capture") }
    }
    if (lease == null && candidate != null) {
        OutlinedButton(enabled = !checking, onClick = {
            checking = true
            runtime.launch {
                try { attachment.authorize(candidate, runtime.confirm(candidate)) }
                finally { checking = false }
            }
        }) { Text("Authorize fixture test") }
    }
    if (lease != null) {
        Text("PCM · ${lease.amplitude} · mix capture")
        Text("Requested ${probe.requested} · Attached ${probe.attached} · Control ${probe.reading?.controllable ?: "—"} · Enabled ${probe.reading?.enabled ?: "—"}")
        Text("Depth · ${probe.depth}%")
        if (!state.isolatedChainConfirmed) {
            OutlinedButton(enabled = !state.finishing, onClick = attachment::confirmIsolation) { Text("Confirm isolated effect chain") }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (probe.requested) {
                OutlinedButton(enabled = !state.finishing, onClick = attachment::release) { Text("Release external effect") }
            } else {
                OutlinedButton(enabled = state.isolatedChainConfirmed && !checking && !state.finishing, onClick = {
                    val current = state.candidate ?: return@OutlinedButton
                    checking = true
                    runtime.launch {
                        try { attachment.startEffect(runtime.confirm(current)) }
                        finally { checking = false }
                    }
                }) { Text("Attach external effect") }
            }
            OutlinedButton(enabled = !state.finishing, onClick = { attachment.finish() }) { Text("Finish fixture test") }
        }
        if (probe.awakened) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 50, 100).forEach { depth ->
                    OutlinedButton(enabled = probe.depth != depth, onClick = { attachment.depth(depth) }) {
                        Text("Depth $depth%")
                    }
                }
            }
        }
        Text(when {
            !permission -> "Mix measurement permission unavailable"
            settled && average?.levelDb != null -> "Global bass ${average.levelDb} dB relative"
            settled -> "Settled FFT is below the tap resolution"
            else -> spectrum.message ?: "Waiting for a settled measurement"
        })
        OutlinedButton(enabled = settled && !state.finishing, onClick = {
            val fft = if (average?.levelDb == null) "below_resolution" else "measured"
            attachment.recordCheckpoint(probe.measurementRevision, "global_fft=$fft ${average.describe("global")}")
        }) { Text("Record measurement checkpoint") }
    }
    probe.reading?.dynamics?.let { DynamicsDetails(it) }
    state.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
}
