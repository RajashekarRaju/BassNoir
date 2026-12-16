package com.developersbreach.bassnoir.feasibility.session

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import android.os.SystemClock
import android.util.Log
import com.developersbreach.bassnoir.audio.engine.ProbeEngine
import com.developersbreach.bassnoir.feasibility.diagnostics.ProbeDiagnostics
import com.developersbreach.bassnoir.feasibility.probe.AndroidAudioProbe
import com.developersbreach.bassnoir.production.domain.Attachment
import com.developersbreach.bassnoir.production.domain.Availability
import com.developersbreach.bassnoir.production.domain.DepthCapability
import com.developersbreach.bassnoir.production.domain.ExpectedRoute
import com.developersbreach.bassnoir.production.domain.NativeControl
import com.developersbreach.bassnoir.production.domain.NativeEnabled
import com.developersbreach.bassnoir.production.domain.PlaybackBackend
import com.developersbreach.bassnoir.production.domain.PlaybackCommand
import com.developersbreach.bassnoir.production.domain.PlaybackFailure
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.ProcessingEvidence
import java.io.File
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

/** Foreground, supervised experiment. No exported component, restored authorization or background service. */
internal class SupervisedPlaybackBackend(
    private val context: Context,
    override val expectedRoute: StateFlow<ExpectedRoute>,
    private val playerSessions: PlayerSessionVerification? = null,
) : PlaybackBackend {

    override val supportsCleanupVerification = true

    override fun verifyCleanup(
        generation: Long,
    ) {
        if (busy || generation != this.generation || request != PlaybackRequest.Dormant) return
        scope.launch { finish(reason = "cleanup_retry") }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val directory = File(context.filesDir, "spotify-home").apply { mkdirs() }
    private val uncertain = File(directory, "uncertain")
    private val requestFile = File(directory, "request.json")
    private val responseFile = File(directory, "response.json")
    private val verificationLock = Mutex()
    private var generation = 0L
    private var request = PlaybackRequest.Dormant
    private var desiredDepth = 0
    private var busy = false
    private var session = 0
    private var routeAtArm: ExpectedRoute = ExpectedRoute.Unknown
    private var meter: Visualizer? = null
    private var monitorReleased = true
    private var pendingDepth: Int? = null
    private val mutable = MutableStateFlow(
        ProcessingEvidence(
            availability = Availability.Unavailable,
            attachment = if (uncertain.exists()) Attachment.Unknown else Attachment.Detached,
            enabled = if (uncertain.exists()) NativeEnabled.Unknown else NativeEnabled.Disabled,
            depthCapability = DepthCapability.Adjustable,
            failure = if (uncertain.exists()) PlaybackFailure.ReleaseFailed else null,
        ),
    )
    override val processing = mutable.asStateFlow()
    private val diagnostics = ProbeDiagnostics(
        sink = { Log.d("BassNoirSpotify", it) },
        expectedRoute = { "expected:${expectedRoute.value}" },
    )
    private val probe = AndroidAudioProbe(diagnostics = diagnostics)
    private val attachment = ExternalAttachment(
        reserve = { true },
        unlock = {},
        attach = { id, changed -> probe.attach(ProbeEngine.DYNAMICS_PROCESSING, id, changed) },
        log = { event, run, details -> Log.d("BassNoirSpotify", "event=$event run=$run $details") },
        route = { "expected:${expectedRoute.value}" },
        elapsed = SystemClock::elapsedRealtime,
        stopCapture = { done -> done(true) },
    )

    init {
        requestFile.delete()
        responseFile.delete()
        scope.launch {
            attachment.state.collect { current ->
                val active = current.labProbe.awakened && !current.finishing
                if (active) {
                    mutable.value = ProcessingEvidence(
                        generation = generation,
                        availability = Availability.Available,
                        attachment = Attachment.Attached,
                        control = NativeControl.Held,
                        enabled = NativeEnabled.Enabled,
                        depthCapability = DepthCapability.Adjustable,
                        actualDepth = current.labProbe.depth,
                    )
                } else if (uncertain.exists() && !busy && !current.finishing && current.runId == null) {
                    finish(reason = if (request == PlaybackRequest.Dormant) "user" else "native_stop")
                }
            }
        }
        scope.launch {
            while (true) {
                delay(65.milliseconds)
                val current = attachment.state.value
                val run = current.runId ?: continue
                if (expectedRoute.value != routeAtArm || expectedRoute.value !is ExpectedRoute.Output) {
                    attachment.finish(reason = "route_or_foreground_lost")
                    continue
                }
                val reading = Visualizer.MeasurementPeakRms()
                try {
                    if (meter?.getMeasurementPeakRms(reading) == Visualizer.SUCCESS) {
                        attachment.onMixPeak(run, current.labProbe.measurementRevision, reading.mPeak)
                    }
                } catch (_: RuntimeException) {
                    attachment.onMixCaptureEnded(runId = run)
                }
                attachment.checkMixMonitor(runId = run)
                val depth = pendingDepth
                if (depth != null && (depth == 0 || attachment.state.value.mixReadyForBoost)) {
                    pendingDepth = null
                    attachment.depth(value = depth)
                }
            }
        }
        scope.launch {
            while (true) {
                delay(400.milliseconds)
                if (!busy && uncertain.exists() && attachment.state.value.nativeCleanup == NativeCleanup.Restored &&
                    attachment.state.value.runId == null
                ) {
                    finish(reason = if (request == PlaybackRequest.Dormant) "user" else "pending_cleanup")
                }
                if (busy || !attachment.state.value.labProbe.awakened) continue
                val verified = verify(phase = "active", target = session)
                if (verified == null) finish(reason = "native_session_or_host_lost")
            }
        }
    }

    override fun submit(
        command: PlaybackCommand,
    ) {
        when (command) {
            is PlaybackCommand.Request -> {
                if (command.generation <= generation) return
                generation = command.generation
                request = command.request
                desiredDepth = command.depth
                if (request == PlaybackRequest.Dormant) {
                    // Disable synchronously, even if a host challenge is outstanding.
                    pendingDepth = null
                    attachment.finish(reason = "user")
                    if (!busy) scope.launch { finish(reason = "user") }
                } else if (!busy && !uncertain.exists()) {
                    scope.launch { awaken() }
                } else {
                    publish(failure = PlaybackFailure.ReleaseFailed, clean = false)
                }
            }

            is PlaybackCommand.Depth -> {
                if (command.generation == generation && request == PlaybackRequest.Awakened) {
                    desiredDepth = command.depth
                    pendingDepth = command.depth
                }
            }
        }
    }

    private suspend fun awaken() {
        busy = true
        val attempt = generation
        mutable.value = mutable.value.copy(generation = generation, attachment = Attachment.Checking)
        val verified = verify(phase = "preflight", target = 0)
        val monitorAllowed =
            context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!monitorAllowed) {
            Log.w("BassNoirSpotify", "Output-mix monitoring permission absent; rerun supervised preparation")
        }
        if (verified == null || attempt != generation || request != PlaybackRequest.Awakened ||
            expectedRoute.value !is ExpectedRoute.Output || !monitorAllowed
        ) {
            busy = false
            publish(
                failure = if (request == PlaybackRequest.Awakened) {
                    PlaybackFailure.AttachFailed
                } else {
                    null
                },
                clean = true,
            )
            return
        }
        session = verified
        routeAtArm = expectedRoute.value
        uncertain.writeText(session.toString())
        // No suspension between consuming the single-use native preflight and native construction.
        attachment.startOperatorSession(session = session)
        try {
            if (attachment.state.value.labProbe.awakened) {
                meter = Visualizer(0)
                meter?.let {
                    monitorReleased = false
                    check(it.setMeasurementMode(Visualizer.MEASUREMENT_MODE_PEAK_RMS) == Visualizer.SUCCESS)
                    check(it.setEnabled(true) == Visualizer.SUCCESS)
                }
                pendingDepth = desiredDepth
            }
        } catch (error: RuntimeException) {
            Log.w("BassNoirSpotify", "Mix monitor unavailable; stopping", error)
            attachment.finish(reason = "monitor_unavailable")
        }
        busy = false
        if (!attachment.state.value.labProbe.awakened) finish(reason = "attach_failed")
    }

    private suspend fun finish(
        reason: String,
    ) {
        if (busy) return
        busy = true
        pendingDepth = null
        attachment.finish(reason = reason)
        try {
            meter?.release()
            monitorReleased = true
        } catch (_: RuntimeException) {
            monitorReleased = false
        }
        meter = null
        mutable.value = mutable.value.copy(
            generation = generation,
            attachment = if (uncertain.exists()) Attachment.Checking else Attachment.Unknown,
            control = NativeControl.Unknown,
            enabled = NativeEnabled.Unknown,
            actualDepth = null,
            failure = if (request == PlaybackRequest.Awakened) PlaybackFailure.ServiceFailed else null,
        )
        val native = attachment.state.value.nativeCleanup
        val chainGone = if (uncertain.exists()) verify(phase = "cleanup", target = session) != null else true
        val restorationKnown = native == NativeCleanup.Restored ||
            (native == NativeCleanup.NotAttempted && (playerSessions == null || !uncertain.exists()))
        val clean = chainGone && monitorReleased && restorationKnown
        if (clean) uncertain.delete()
        publish(
            failure = if (!clean) {
                PlaybackFailure.ReleaseFailed
            } else if (reason == "user" || reason == "cleanup_retry") {
                null
            } else {
                PlaybackFailure.ServiceFailed
            },
            clean = clean,
        )
        Log.i("BassNoirSpotify", "event=HOME_CLEANUP reason=$reason native=$native chain_gone=$chainGone clean=$clean")
        busy = false
    }

    private fun publish(
        failure: PlaybackFailure?,
        clean: Boolean,
    ) {
        mutable.value = ProcessingEvidence(
            generation = generation,
            availability = if (failure == PlaybackFailure.AttachFailed) {
                Availability.Unavailable
            } else {
                mutable.value.availability
            },
            attachment = if (clean) Attachment.Detached else Attachment.Unknown,
            enabled = if (clean) NativeEnabled.Disabled else NativeEnabled.Unknown,
            depthCapability = DepthCapability.Adjustable,
            failure = failure,
        )
    }

    private suspend fun verify(
        phase: String,
        target: Int,
    ): Int? {
        return verificationLock.withLock {
            if (playerSessions != null) {
                runCatching { playerSessions?.verify(phase = phase, target = target) }.getOrNull()
            } else {
                verifyLocked(phase = phase, target = target)
            }
        }
    }

    private suspend fun verifyLocked(
        phase: String,
        target: Int,
    ): Int? {
        val nonce = UUID.randomUUID().toString()
        val start = SystemClock.elapsedRealtime()
        responseFile.delete()
        requestFile.writeText(
            JSONObject()
                .put("nonce", nonce)
                .put("phase", phase)
                .put("session", target)
                .toString(),
        )
        try {
            while (SystemClock.elapsedRealtime() - start < 2_000) {
                val response = runCatching { JSONObject(responseFile.readText()) }.getOrNull()
                if (response?.optString("nonce") == nonce) {
                    val id = response.optInt("session")
                    return id.takeIf {
                        response.optBoolean(
                            "ok",
                        ) && acceptsVerifiedSession(phase = phase, session = it)
                    }
                }
                delay(25.milliseconds)
            }
            return null
        } finally {
            requestFile.delete()
            responseFile.delete()
        }
    }
}
