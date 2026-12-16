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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.developersbreach.bassnoir.R
import com.developersbreach.bassnoir.audio.engine.ReferenceDynamicsEffect
import com.developersbreach.bassnoir.audio.engine.ReferenceDynamicsProfile
import com.developersbreach.bassnoir.audio.engine.initialConfig
import com.developersbreach.bassnoir.audio.session.SpectrumTarget
import com.developersbreach.bassnoir.feasibility.diagnostics.BASS_DIAG_TAG
import com.developersbreach.bassnoir.feasibility.diagnostics.ProbeDiagnostics
import com.developersbreach.bassnoir.feasibility.diagnostics.describe
import com.developersbreach.bassnoir.feasibility.probe.AudioProbeController
import com.developersbreach.bassnoir.feasibility.session.ExternalAttachment
import com.developersbreach.bassnoir.feasibility.session.ExternalAttachmentState
import com.developersbreach.bassnoir.feasibility.session.FixtureConsentClient
import com.developersbreach.bassnoir.feasibility.session.FixtureLease
import com.developersbreach.bassnoir.feasibility.session.HeadroomProfile
import com.developersbreach.bassnoir.feasibility.session.SessionAnnouncement
import com.developersbreach.bassnoir.feasibility.visualization.AudioSpectrumMonitor
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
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
    val expectedRoute: () -> String,
) {

    private val consent = FixtureConsentClient(context = context)
    private val profile = ReferenceDynamicsProfile()
    private var capture: Job? = null
    private var captureFailed = false
    private val diagnostics = ProbeDiagnostics(
        sink = { message ->
            logProbe(message = message)
        },
        expectedRoute = expectedRoute,
    )

    val monitor = AudioSpectrumMonitor(diagnostics = diagnostics)
    val attachment: ExternalAttachment = ExternalAttachment(
        reserve = probe::reserveExternalLab,
        unlock = probe::releaseExternalLab,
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
                ReferenceDynamicsEffect(
                    effect = effect,
                    sessionId = session,
                    profile = profile,
                    reportEvent = diagnostics::event,
                    onChanged = changed,
                    experimentalInputGain = attachment.state.value.headroomProfile
                        .takeUnless { it == HeadroomProfile.REFERENCE }
                        ?.let { selected -> selected::inputGainDb },
                )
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
        route = expectedRoute,
        elapsed = SystemClock::elapsedRealtime,
        stopCapture = { done ->
            val job = capture
            if (job == null) {
                done(true)
            } else {
                job.invokeOnCompletion { cause ->
                    capture = null
                    done(!captureFailed && (cause == null || cause is CancellationException))
                }
                job.cancel()
            }
        },
    )

    private val meterState = attachment.state
        .map { it.labProbe }
        .stateIn(scope, SharingStarted.Eagerly, attachment.state.value.labProbe)

    init {
        diagnostics.state = { attachment.state.value.labProbe }
    }

    private fun logProbe(
        message: String,
    ) {
        attachment.state.value.runId
            ?.let {
                Log.d(BASS_DIAG_TAG, "$message external_run_id=$it")
            }
    }

    fun beginCapture(
        id: String,
    ) {
        val state = attachment.state.value
        if (state.runId != id || state.finishing || capture?.isCompleted == false) return
        captureFailed = false
        val job = scope.launch(start = CoroutineStart.LAZY) {
            val watchdog = launch {
                while (true) {
                    delay(100.milliseconds)
                    attachment.checkMixMonitor(runId = id)
                }
            }
            try {
                monitor.capture(SpectrumTarget(sessionId = 0, compareGlobal = false), meterState) { revision, peak ->
                    attachment.onMixPeak(runId = id, revision = revision, peakMb = peak)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: RuntimeException) {
                captureFailed = true
                Log.w(BASS_DIAG_TAG, "External mix capture stopped", error)
            } finally {
                watchdog.cancel()
                attachment.onMixCaptureEnded(runId = id)
            }
        }
        capture = job
        job.start()
    }

    suspend fun confirm(
        candidate: SessionAnnouncement,
    ): FixtureLease? {
        return try {
            consent.confirm(candidate)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: RuntimeException) {
            null
        }
    }

    fun measureAllowed(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun launch(
        action: suspend () -> Unit,
    ): Job {
        return scope.launch { action() }
    }
}

@Composable
internal fun ExternalAttachmentPanel(
    runtime: ExternalAttachmentRuntime,
    granted: Boolean,
) {
    val attachment = runtime.attachment
    val state by attachment.state.collectAsState()
    val spectrum by runtime.monitor.state.collectAsState()
    var localPermission by remember {
        mutableStateOf(false)
    }
    var checking by remember {
        mutableStateOf(false)
    }
    var fixtureHome by remember { mutableStateOf<Pair<String, ExternalAttachmentState>?>(null) }
    var unknownHomeRoute by remember { mutableStateOf(false) }
    val permission = granted || localPermission || runtime.measureAllowed()
    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        localPermission = it
    }
    val candidate = state.candidate
    val lease = state.lease
    if (lease != null) {
        FixtureCapturePanel(lease = lease, granted = permission)
    }
    val trial = state.spotifyTrial
    val spotify = trial?.candidate ?: state.spotifyCandidate
    val run = state.runId
    val probe = state.labProbe
    val average = spectrum.bassAverages?.takeIf { it.revision == probe.measurementRevision }?.global
    val settled = (average?.sampleSpanMs ?: 0) >= 2_500
    LaunchedEffect(run, permission) {
        if (run == null || !permission) return@LaunchedEffect
        runtime.beginCapture(run)
    }
    LaunchedEffect(run) {
        if (run == null) return@LaunchedEffect
        val route = trial?.expectedRoute ?: runtime.expectedRoute()
        while (true) {
            delay(350.milliseconds)
            if (!attachment.verifyRoute(route)) {
                return@LaunchedEffect
            }
            if (lease != null && candidate != null) {
                attachment.verify(runtime.confirm(candidate))
            }
        }
    }

    HorizontalDivider()
    Text("External DynamicsProcessing", style = MaterialTheme.typography.titleMedium)
    if (trial == null) {
        Text(
            candidate?.let { "Fixture session ${it.sessionId} · verified delivery sender" }
                ?: "Awaiting a fixture announcement",
        )
        Text(
            when {
                lease == null -> "Fixture consent and user authorization required"
                !state.isolatedChainConfirmed -> "Authorized · native effect chain check pending"
                else -> "Authorized · isolated chain confirmed"
            },
        )
    }
    if (!permission) {
        OutlinedButton(
            onClick = {
                permissionRequest.launch(Manifest.permission.RECORD_AUDIO)
            },
        ) {
            Text("Allow spectrum capture")
        }
    }
    if (run == null) {
        Text("Fixture gain staging · ${state.headroomProfile} · experimental")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeadroomProfile.entries.forEach { profile ->
                OutlinedButton(
                    onClick = {
                        attachment.selectHeadroomProfile(profile)
                    },
                ) {
                    Text(profile.name)
                }
            }
        }
    }
    if (run == null && candidate != null) {
        OutlinedButton(
            enabled = !checking,
            onClick = {
                checking = true
                runtime.launch {
                    try {
                        attachment.authorize(candidate, runtime.confirm(candidate))
                    } finally {
                        checking = false
                    }
                }
            },
        ) {
            Text("Authorize fixture test")
        }
    }
    if (lease == null) {
        Text("Spotify operator test · debug only", style = MaterialTheme.typography.titleSmall)
        Text(
            "Previous Spotify OPENs had no public sender identity. Corroborate the active native track and its route in AudioFlinger and audio policy.",
        )
        Text(
            spotify?.let {
                "${it.announcement.reportedPackage} · Session ${it.sessionId} · ${it.announcement.identity.label}"
            } ?: "Awaiting a fresh Spotify OPEN",
        )
        if (trial == null && spotify != null) {
            OutlinedButton(
                enabled = run == null,
                onClick = {
                    attachment.authorizeSpotify(spotify)
                },
            ) {
                Text("Authorize this Spotify test")
            }
        }
    }
    if (run != null) {
        if (lease != null) {
            Text("PCM · ${lease.amplitude} · mix capture")
        }
        if (trial != null) {
            Text(
                when {
                    trial.released -> "Released · fresh OPEN and authorization required to attach again"
                    state.isolatedChainConfirmed -> "Operator authorized · initial native preflight confirmed"
                    else -> "Operator authorized · native preflight pending"
                },
            )
            if (!trial.released && !probe.requested) {
                Text(
                    "Verify Spotify is playing this session on the expected route, both test tones are stopped, and the target has no effect chain. Repeat this check immediately before attaching. A shared engine can change between the check and attachment.",
                )
            }
        }
        Text(
            "Requested ${probe.requested} · Attached ${probe.attached} · Control ${probe.reading?.controllable ?: "—"} · Enabled ${probe.reading?.enabled ?: "—"}",
        )
        Text("Depth · ${probe.depth}%")
        if (lease != null && !state.isolatedChainConfirmed) {
            OutlinedButton(enabled = !state.finishing, onClick = attachment::confirmIsolation) {
                Text("Confirm isolated effect chain")
            }
        }
        if (lease != null && state.isolatedChainConfirmed && !probe.requested &&
            state.headroomProfile == HeadroomProfile.REFERENCE
        ) {
            OutlinedButton(
                enabled = !state.finishing && !checking && permission,
                onClick = {
                    val expected = runtime.expectedRoute()
                    unknownHomeRoute = !expected.startsWith("expected:")
                    if (!unknownHomeRoute && attachment.armFixtureHome()) {
                        fixtureHome = expected to attachment.state.value
                    }
                },
            ) {
                Text(stringResource(R.string.fixture_home_open))
            }
            if (unknownHomeRoute) Text(stringResource(R.string.fixture_home_route_required))
        }
        if (trial != null && !trial.released && !state.isolatedChainConfirmed) {
            OutlinedButton(enabled = !state.finishing, onClick = attachment::confirmSpotifyPreflight) {
                Text("Confirm native preflight")
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (probe.requested) {
                OutlinedButton(enabled = !state.finishing, onClick = attachment::release) {
                    Text("Release external effect")
                }
            } else if (lease != null) {
                OutlinedButton(
                    enabled = state.isolatedChainConfirmed && !checking && !state.finishing,
                    onClick = {
                        val current = state.candidate ?: return@OutlinedButton
                        checking = true
                        runtime.launch {
                            try {
                                attachment.startEffect(runtime.confirm(current))
                            } finally {
                                checking = false
                            }
                        }
                    },
                ) {
                    Text("Attach external effect")
                }
            } else if (trial != null && !trial.released) {
                OutlinedButton(
                    enabled = state.isolatedChainConfirmed && !state.finishing,
                    onClick = attachment::startSpotifyEffect,
                ) {
                    Text("Confirm repeated preflight and attach")
                }
            }
            if (trial != null && !trial.released) {
                OutlinedButton(
                    enabled = !state.finishing,
                    onClick = {
                        attachment.finish("operator_aborted")
                    },
                ) {
                    Text("Abort Spotify test")
                }
            }
            OutlinedButton(enabled = !state.finishing, onClick = { attachment.finish() }) {
                Text(if (lease != null) "Finish fixture test" else "Finish Spotify test")
            }
        }
        if (probe.awakened) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 50, 100).forEach { depth ->
                    OutlinedButton(
                        enabled = probe.depth != depth &&
                            (depth == 0 || state.mixPeakThresholdMb == null || state.mixReadyForBoost),
                        onClick = {
                            attachment.depth(depth)
                        },
                    ) {
                        Text("Depth $depth%")
                    }
                }
            }
        }
        val waitingForPeak = probe.awakened && state.mixPeakThresholdMb != null && !state.mixReadyForBoost
        Text(
            when {
                !permission -> "Mix measurement permission unavailable"
                waitingForPeak -> "Waiting for a fresh mix peak below the stop threshold"
                settled && average?.levelDb != null -> "Global bass ${average.levelDb} dB relative"
                settled -> "Settled FFT is below the tap resolution"
                else -> spectrum.message ?: "Waiting for a settled measurement"
            },
        )
        val preflightReady = trial == null || trial.released || state.isolatedChainConfirmed
        OutlinedButton(
            enabled = preflightReady && (settled || trial != null) && !state.finishing,
            onClick = {
                val fft = when {
                    !settled -> "unavailable"
                    average?.levelDb == null -> "below_resolution"
                    else -> "measured"
                }
                val measurement = if (settled) {
                    " ${average.describe("global")}"
                } else {
                    ""
                }
                attachment.recordCheckpoint(probe.measurementRevision, "global_fft=$fft$measurement")
            },
        ) {
            Text(
                if (trial != null && !settled) {
                    "Record checkpoint without settled FFT"
                } else {
                    "Record measurement checkpoint"
                },
            )
        }
    }
    probe.reading?.dynamics?.let {
        DynamicsDetails(reading = it)
    }
    state.message?.let {
        Text(it, color = MaterialTheme.colorScheme.error)
    }
    fixtureHome?.let { (expected, armed) ->
        FixtureHomeDialog(runtime = runtime, routeAtArm = expected, armed = armed, close = { fixtureHome = null })
    }
}
