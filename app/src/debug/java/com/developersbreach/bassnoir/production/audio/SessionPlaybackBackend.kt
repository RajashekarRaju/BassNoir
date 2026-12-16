package com.developersbreach.bassnoir.production.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Visualizer
import android.os.SystemClock
import android.util.Log
import com.developersbreach.bassnoir.audio.engine.ReferenceDynamicsEffect
import com.developersbreach.bassnoir.audio.engine.ReferenceDynamicsProfile
import com.developersbreach.bassnoir.audio.engine.initialConfig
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
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Player-announced compatibility. Never claims an independent native ownership/inventory audit. */
internal class SessionPlaybackBackend(
    private val context: Context,
    override val expectedRoute: StateFlow<ExpectedRoute>,
    private val execution: AudioExecutionHost,
    private val journal: File = File(context.filesDir, "audio-session-uncertain"),
) : PlaybackBackend,
    AutoCloseable {

    override val requiresMonitoringPermission = true
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutable = MutableStateFlow(
        ProcessingEvidence(
            availability = Availability.Available,
            attachment = if (journal.exists()) Attachment.Unknown else Attachment.Detached,
            enabled = if (journal.exists()) NativeEnabled.Unknown else NativeEnabled.Disabled,
            depthCapability = DepthCapability.Adjustable,
            failure = if (journal.exists()) PlaybackFailure.ReleaseFailed else null,
        ),
    )
    override val processing = mutable.asStateFlow()
    private var generation = 0L
    private var request = PlaybackRequest.Dormant
    private var depth = 0
    private var applied = 0
    private var effect: ReferenceDynamicsEffect? = null
    private var meter: Visualizer? = null
    private var monitorAt = 0L
    private var route: ExpectedRoute = ExpectedRoute.Unknown
    private var busy = false
    private var activation: Job? = null
    private val sessions: PlayerSessionSource = PlayerSessionSource(
        context = context,
        onClosed = { _, _ ->
            nativeWork { if (effect != null) stop(failure = PlaybackFailure.ServiceFailed) }
        },
        onOpened = { _, _ -> },
    )

    private val crashGuard = AudioCrashGuard.install {
        activation?.cancel()
        stop()
        scope.cancel()
        Log.i("BassNoirAudio", "event=fatal_exception_cleanup")
    }

    private fun nativeWork(
        block: () -> Unit,
    ) {
        val guard = crashGuard
        if (guard == null) block() else guard.run(block)
    }

    init {
        scope.launch {
            while (true) {
                delay(65.milliseconds)
                nativeWork { monitor() }
            }
        }
    }

    private fun monitor() {
        if (effect == null && !busy && journal.exists()) recoverAbandonedLease()
        if (effect == null || busy) return
        try {
            if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                stop(failure = PlaybackFailure.MonitoringUnavailable)
                return
            }
            check(execution.ready.value == generation)
            check(expectedRoute.value == route && route is ExpectedRoute.Output)
            check(sessions.current())
            val native = checkNotNull(effect).read()
            check(native.dynamics?.discrepancies?.all { it.isEmpty() } == true)
            if (!native.controllable) {
                stop(failure = PlaybackFailure.ControlLost)
                return
            }
            check(native.enabled)
            val measurement = Visualizer.MeasurementPeakRms()
            if (meter?.getMeasurementPeakRms(measurement) == Visualizer.SUCCESS) {
                monitorAt = SystemClock.elapsedRealtime()
                if (applied > 0 && measurement.mPeak >= -3_000) {
                    stop(failure = PlaybackFailure.ServiceFailed)
                    return
                }
                if (depth != applied && (depth == 0 || measurement.mPeak < -3_000)) {
                    checkNotNull(effect).setDepth(depth)
                    val confirmed = checkNotNull(effect).read()
                    check(confirmed.dynamics?.discrepancies?.all { it.isEmpty() } == true)
                    check(depth == 0 || confirmed.dynamics?.channels?.all { it.limiterEnabled } == true)
                    applied = depth
                }
            }
            if (SystemClock.elapsedRealtime() - monitorAt >= 750) {
                stop(failure = PlaybackFailure.MonitoringUnavailable)
                return
            }
            publish(
                active = true,
                failure = PlaybackFailure.HeadroomUnavailable.takeIf { depth > 0 && applied == 0 },
            )
        } catch (_: RuntimeException) {
            stop(failure = PlaybackFailure.ServiceFailed)
        }
    }

    private fun recoverAbandonedLease() {
        try {
            val (id, owner) = sessions.solePlayingClaim() ?: return
            // Only a different announced lease retires uncertainty. The old native settings
            // are not independently audited or declared restored by this protocol transition.
            if (SessionRecovery.replaced(journal.readText(), id, owner) && journal.delete()) {
                publish(clean = true)
            }
        } catch (_: IOException) {
            // Preserve uncertainty when the recovery record cannot be read or removed.
        } catch (_: RuntimeException) {
            // A failed platform playback query grants no recovery authority.
        }
    }

    override fun submit(
        command: PlaybackCommand,
    ) {
        nativeWork { applyCommand(command = command) }
    }

    private fun applyCommand(
        command: PlaybackCommand,
    ) {
        when (command) {
            is PlaybackCommand.Request -> {
                if (command.generation <= generation) return
                activation?.cancel()
                busy = false
                generation = command.generation
                request = command.request
                depth = command.depth
                if (request == PlaybackRequest.Dormant) {
                    stop()
                } else {
                    val attempt = generation
                    activation = scope.launch { awaken(attempt = attempt) }
                }
            }

            is PlaybackCommand.Depth -> {
                if (command.generation == generation && request == PlaybackRequest.Awakened) depth = command.depth
            }
        }
    }

    private suspend fun awaken(
        attempt: Long,
    ) {
        var prepared = false
        nativeWork { prepared = prepare(attempt = attempt) }
        if (!prepared) return
        val ready = withTimeoutOrNull(3_000.milliseconds) { execution.ready.first { it == attempt } }
        if (attempt != generation || request != PlaybackRequest.Awakened) {
            busy = false
            return
        }
        try {
            check(ready == attempt)
            var candidate = sessions.arm()
            if (candidate == null) {
                publish(clean = true, failure = PlaybackFailure.SessionUnavailable)
                while (candidate == null) {
                    delay(500.milliseconds)
                    candidate = sessions.arm()
                }
            }
            nativeWork {
                if (attempt == generation && request == PlaybackRequest.Awakened) {
                    attach(session = checkNotNull(candidate))
                }
            }
        } catch (_: IOException) {
            nativeWork { stop(failure = PlaybackFailure.ReleaseFailed) }
        } catch (_: RuntimeException) {
            nativeWork { stop(failure = PlaybackFailure.AttachFailed) }
        } finally {
            nativeWork { busy = false }
        }
    }

    private fun prepare(
        attempt: Long,
    ): Boolean {
        if (busy || effect != null || journal.exists()) {
            publish(failure = PlaybackFailure.ReleaseFailed)
            return false
        }
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            publish(clean = true, failure = PlaybackFailure.MonitoringUnavailable)
            return false
        }
        if (!execution.start(attempt)) {
            publish(clean = true, failure = PlaybackFailure.AttachFailed)
            return false
        }
        busy = true
        mutable.value = mutable.value.copy(generation = generation, attachment = Attachment.Checking)
        return true
    }

    private fun attach(
        session: Int,
    ) {
        check(crashGuard != null)
        check(session > 0 && expectedRoute.value is ExpectedRoute.Output)
        route = expectedRoute.value
        // Monitor is a real output-mix meter, never microphone input or a processing fallback.
        meter = Visualizer(0)
        meter?.let {
            check(it.setMeasurementMode(Visualizer.MEASUREMENT_MODE_PEAK_RMS) == Visualizer.SUCCESS)
            check(it.setEnabled(true) == Visualizer.SUCCESS)
        }
        check(sessions.current() && expectedRoute.value == route)
        journal.writeText("$session|${checkNotNull(sessions.owner(session))}")
        val native = DynamicsProcessing(0, session, ReferenceDynamicsProfile().initialConfig())
        try {
            check(native.hasControl())
            check(!native.getEnabled())
            check(native.channelCount > 0)
            repeat(native.channelCount) { channel ->
                check(native.getLimiterByChannelIndex(channel).isInUse)
            }
            effect = ReferenceDynamicsEffect(
                effect = native,
                sessionId = session,
                profile = ReferenceDynamicsProfile(),
                reportEvent = { event, id, details ->
                    Log.d("BassNoirAudio", "event=$event session=$id ${details()}")
                },
                onChanged = { lost ->
                    nativeWork { if (lost && !busy) stop(failure = PlaybackFailure.ControlLost) }
                },
            )
        } catch (error: RuntimeException) {
            native.release()
            throw error
        }
        checkNotNull(effect).enable(0)
        val confirmed = checkNotNull(effect).read()
        check(confirmed.enabled && confirmed.controllable)
        check(confirmed.dynamics?.discrepancies?.all { it.isEmpty() } == true)
        applied = 0
        monitorAt = SystemClock.elapsedRealtime()
        publish(
            active = true,
            failure = PlaybackFailure.HeadroomUnavailable.takeIf { depth > 0 },
        )
    }

    private fun stop(
        failure: PlaybackFailure? = null,
    ) {
        val owned = effect
        effect = null
        var clean = owned == null && !journal.exists()
        try {
            if (owned != null) clean = owned.closeAndVerifyRestoration()
        } catch (_: RuntimeException) {
            clean = false
        }
        try {
            meter?.release()
        } catch (_: RuntimeException) {
            clean = false
        }
        meter = null
        if (clean && journal.exists() && !journal.delete()) clean = false
        execution.stop()
        publish(clean = clean, failure = if (clean) failure else PlaybackFailure.ReleaseFailed)
        Log.i("BassNoirAudio", "event=cleanup clean=$clean failure=$failure")
    }

    override fun close() {
        activation?.cancel()
        nativeWork { stop() }
        scope.cancel()
        sessions.close()
        crashGuard?.uninstall()
    }

    private fun publish(
        active: Boolean = false,
        clean: Boolean = false,
        failure: PlaybackFailure? = null,
    ) {
        mutable.value = ProcessingEvidence(
            generation = generation,
            availability = Availability.Available,
            attachment = if (active) {
                Attachment.Attached
            } else if (clean) {
                Attachment.Detached
            } else {
                Attachment.Unknown
            },
            enabled = if (active) {
                NativeEnabled.Enabled
            } else if (clean) {
                NativeEnabled.Disabled
            } else {
                NativeEnabled.Unknown
            },
            control = if (active) NativeControl.Held else NativeControl.Unknown,
            depthCapability = DepthCapability.Adjustable,
            actualDepth = applied.takeIf { active },
            failure = failure,
        )
    }
}
