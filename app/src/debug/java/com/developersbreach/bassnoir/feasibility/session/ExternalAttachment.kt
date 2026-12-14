package com.developersbreach.bassnoir.feasibility.session

import com.developersbreach.bassnoir.audio.engine.ProbeEffect
import com.developersbreach.bassnoir.audio.engine.ProbeEngine
import com.developersbreach.bassnoir.audio.session.ProbeMode
import com.developersbreach.bassnoir.feasibility.probe.ProbeState
import com.developersbreach.bassnoir.feasibility.probe.ToneAmplitude
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

// The native tap normally polls every 65 ms. Allow brief scheduling stalls, then fail closed.
internal const val MIX_PEAK_TIMEOUT_MS = 750L

internal enum class NativeCleanup {
    NotAttempted,
    Pending,
    Restored,
    Unconfirmed,
    Failed,
}

internal data class ExternalAttachmentState(
    val headroomProfile: HeadroomProfile = HeadroomProfile.REFERENCE,
    val candidate: SessionAnnouncement? = null,
    val lease: FixtureLease? = null,
    val spotifyCandidate: SpotifyCandidate? = null,
    val spotifyTrial: SpotifyTrial? = null,
    val runId: String? = null,
    val isolatedChainConfirmed: Boolean = false,
    val labProbe: ProbeState = ProbeState(engine = ProbeEngine.DYNAMICS_PROCESSING, mode = ProbeMode.GLOBAL, depth = 0),
    val message: String? = null,
    val finishing: Boolean = false,
    val nativeCleanup: NativeCleanup = NativeCleanup.NotAttempted,
    val mixReadyForBoost: Boolean = false,
    val fixtureHome: Boolean = false,
    val operatorSession: Int? = null,
) {

    val sessionId: Int? get() = lease?.sessionId ?: operatorSession ?: spotifyTrial?.candidate?.sessionId

    val mixPeakThresholdMb: Int?
        get() = when {
            operatorSession != null || fixtureHome || lease?.signal?.let { it != "PHASE_0_6" } == true -> -300
            spotifyTrial != null -> 0
            else -> null
        }
}

// The test session and the mix measurement target are intentionally separate.
internal class ExternalAttachment(
    private val reserve: () -> Boolean,
    private val unlock: () -> Unit,
    private val attach: (Int, (Boolean) -> Unit) -> ProbeEffect,
    private val log: (String, String, String) -> Unit,
    private val route: () -> String,
    private val elapsed: () -> Long,
    private val stopCapture: ((Boolean) -> Unit) -> Unit,
) {

    private val mutable = MutableStateFlow(ExternalAttachmentState())
    val state = mutable.asStateFlow()
    private var handle: ProbeEffect? = null
    private var generation = 0L
    private var startMs = 0L
    private var checkpoint = 0
    private var failed = false
    private var cleanupFailed = false
    private var lastMixPeakAt: Long? = null

    // Called only after a single-use host challenge verified native Spotify ownership and isolation.
    fun startOperatorSession(
        session: Int,
    ) {
        val current = state.value
        check(session > 0 && current.runId == null)
        check(current.nativeCleanup !in setOf(NativeCleanup.Pending, NativeCleanup.Unconfirmed, NativeCleanup.Failed))
        check(reserve())
        begin(
            current = current.copy(operatorSession = session, headroomProfile = HeadroomProfile.REFERENCE),
            amplitude = null,
        )
        startEffect(session = session)
    }

    fun selectHeadroomProfile(
        profile: HeadroomProfile,
    ) {
        if (state.value.runId != null) return
        mutable.value = state.value.copy(headroomProfile = profile)
    }

    fun onAnnouncement(
        event: SessionAnnouncement,
    ) {
        if (event.isSpotifyAnnouncement()) {
            onSpotifyAnnouncement(event = event)
            return
        }
        val current = state.value
        if (event.reportedPackage != FIXTURE_PACKAGE || event.senderPackage != FIXTURE_PACKAGE ||
            event.identity != SenderIdentity.VERIFIED_MATCH || event.senderUid == null ||
            event.delivery != AnnouncementDelivery.PACKAGE_TARGETED || (event.sessionId ?: 0) <= 0
        ) {
            return
        }
        when {
            event.result == AnnouncementResult.OPENED -> {
                if (current.lease != null && event.sessionId != current.lease.sessionId) {
                    finish(reason = "candidate_replaced")
                }
                mutable.value = state.value.copy(candidate = event)
            }

            event.action == AnnouncementAction.CLOSE &&
                event.result in setOf(AnnouncementResult.CLOSED, AnnouncementResult.UNMATCHED_CLOSE) &&
                current.candidate?.sessionId == event.sessionId && current.candidate?.senderUid == event.senderUid -> {
                mutable.value = current.copy(candidate = null)
                if (current.lease != null) {
                    finish(reason = "fixture_close")
                }
            }
        }
    }

    private fun onSpotifyAnnouncement(
        event: SessionAnnouncement,
    ) {
        val current = state.value
        when {
            event.action == AnnouncementAction.OPEN && event.result == AnnouncementResult.OPENED -> {
                val trial = current.spotifyTrial
                if (trial != null && event.sessionId != trial.candidate.sessionId) {
                    finish(reason = "spotify_candidate_replaced")
                }
                mutable.value = state.value.copy(
                    spotifyCandidate = SpotifyCandidate(announcement = event, observedAtMs = elapsed()),
                )
            }

            event.action == AnnouncementAction.CLOSE &&
                event.result in setOf(AnnouncementResult.CLOSED, AnnouncementResult.UNMATCHED_CLOSE) -> {
                if (current.spotifyCandidate?.sessionId == event.sessionId) {
                    mutable.value = current.copy(spotifyCandidate = null)
                }
                if (current.spotifyTrial?.candidate?.sessionId == event.sessionId) {
                    event(
                        name = "EXTERNAL_ATTACHMENT_INVALIDATED",
                        details = "reason=spotify_close sender_identity=${event.identity}",
                    )
                    finish(reason = "spotify_close")
                }
            }
        }
    }

    fun authorizeSpotify(
        candidate: SpotifyCandidate,
    ) {
        val current = state.value
        if (current.runId != null || current.spotifyCandidate !== candidate) return
        val expectedRoute = route()
        if (!candidate.isFresh(elapsed()) || !expectedRoute.startsWith("expected:") || !reserve()) {
            mutable.value = current.copy(message = "Spotify OPEN is stale, the route is unknown, or the probe is busy.")
            return
        }
        val announcement = candidate.announcement
        val id = begin(
            current = current.copy(
                spotifyTrial = SpotifyTrial(candidate = candidate, expectedRoute = expectedRoute),
                headroomProfile = HeadroomProfile.REFERENCE,
            ),
            amplitude = null,
        )
        log(
            "EXTERNAL_ATTACHMENT_START",
            id,
            "authorized_session=${candidate.sessionId} package=$SPOTIFY_PACKAGE eligibility=spotify_operator " +
                "provenance=implicit_open sender_identity=${announcement.identity} " +
                "sender_uid=${announcement.senderUid ?: "-"} open_received_at_ms=${announcement.receivedAtMs} " +
                "owner_evidence=pending user_authorized=true route=$expectedRoute",
        )
    }

    fun confirmSpotifyPreflight() {
        if (!canAttachSpotify()) return
        if (state.value.isolatedChainConfirmed) return
        mutable.value = state.value.copy(isolatedChainConfirmed = true)
        logSpotifyPreflight(stage = "baseline")
    }

    fun clearSpotifyHistory() {
        mutable.value = state.value.copy(spotifyCandidate = null)
        if (state.value.spotifyTrial != null) {
            finish(reason = "spotify_history_cleared")
        }
    }

    fun startSpotifyEffect() {
        if (!canAttachSpotify() || !state.value.isolatedChainConfirmed) return
        val session = state.value.spotifyTrial
            ?.candidate
            ?.sessionId ?: return
        logSpotifyPreflight(stage = "repeat_immediately_before_attach")
        startEffect(session)
    }

    private fun canAttachSpotify(): Boolean {
        val current = state.value
        val trial = current.spotifyTrial ?: return false
        if (trial.released || current.finishing || current.labProbe.requested || failed) return false
        if (current.spotifyCandidate !== trial.candidate || !trial.candidate.isFresh(elapsed())) {
            observationEnded(reason = "spotify_open_stale_or_changed")
            return false
        }
        if (!verifyRoute(expected = trial.expectedRoute)) {
            return false
        }
        return true
    }

    private fun logSpotifyPreflight(
        stage: String,
    ) {
        event(
            name = "EXTERNAL_ATTACHMENT_PREFLIGHT",
            details = "stage=$stage session=${state.value.sessionId} route=${route()} " +
                "native_evidence=operator_confirmed active_track_match=true route_match=true " +
                "own_tone_stopped=true fixture_inactive=true chain_isolated=true",
        )
    }

    fun authorize(
        candidate: SessionAnnouncement,
        lease: FixtureLease?,
    ) {
        val current = state.value
        if (current.runId != null || current.candidate != candidate) return
        if (lease == null || lease.sessionId <= 0 || lease.sessionId != candidate.sessionId ||
            lease.uid != candidate.senderUid || !reserve()
        ) {
            mutable.value = current.copy(message = "Fixture consent is unavailable or the probe is busy.")
            return
        }
        val id = begin(current = current.copy(lease = lease), amplitude = lease.amplitude)
        log(
            "EXTERNAL_ATTACHMENT_START",
            id,
            "authorized_session=${lease.sessionId} package=$FIXTURE_PACKAGE sender_uid=${lease.uid} " +
                "provenance=verified_targeted_open owner_evidence=same_signature_fixture_binder " +
                "user_authorized=true pcm_amplitude=${lease.amplitude} signal=${lease.signal} profile=${current.headroomProfile} route=${route()}",
        )
    }

    private fun begin(
        current: ExternalAttachmentState,
        amplitude: ToneAmplitude?,
    ): String {
        val id = UUID.randomUUID().toString()
        startMs = elapsed()
        checkpoint = 0
        failed = false
        cleanupFailed = false
        lastMixPeakAt = null
        mutable.value = current.copy(
            runId = id,
            message = null,
            labProbe = current.labProbe.copy(
                depth = 0,
                playingAmplitude = amplitude,
                measurementRevision = current.labProbe.measurementRevision + 1,
            ),
        )
        return id
    }

    fun confirmIsolation() {
        val current = state.value
        if (current.lease == null || current.finishing || current.labProbe.requested || failed) return
        mutable.value = current.copy(isolatedChainConfirmed = true)
        event(
            name = "EXTERNAL_ATTACHMENT_PREFLIGHT",
            details = "chain_check=operator_confirmed session=${current.lease.sessionId}",
        )
    }

    fun armFixtureHome(): Boolean {
        val current = state.value
        if (current.runId == null || current.lease == null || current.candidate == null ||
            !current.isolatedChainConfirmed || current.finishing ||
            current.labProbe.requested || current.fixtureHome || current.headroomProfile != HeadroomProfile.REFERENCE ||
            current.nativeCleanup in setOf(NativeCleanup.Pending, NativeCleanup.Unconfirmed, NativeCleanup.Failed)
        ) {
            return false
        }
        mutable.value = current.copy(fixtureHome = true)
        return true
    }

    fun startEffect(
        confirmed: FixtureLease?,
    ) {
        val current = state.value
        val lease = current.lease ?: return
        if (current.finishing || current.labProbe.requested || !current.isolatedChainConfirmed || failed) return
        if (confirmed != lease || lease.sessionId <= 0) {
            revoke(reason = "consent_changed")
            return
        }
        startEffect(lease.sessionId)
    }

    private fun startEffect(
        session: Int,
    ) {
        check(session > 0)
        val attempt = ++generation
        mutable.value = state.value.copy(nativeCleanup = NativeCleanup.Pending)
        updateProbe {
            it.copy(requested = true, attemptedSessionId = session, depth = 0)
        }
        event(name = "EXTERNAL_ATTACHMENT_ATTEMPT", details = "session=$session depth=0")
        try {
            val effect = attach(session) { interrupted ->
                if (generation == attempt && interrupted) {
                    fail(message = "Native effect control or enabled state was lost.")
                }
            }
            if (generation != attempt) {
                effect.close()
                return
            }
            handle = effect
            val initial = effect.read()
            check(initial.controllable && !initial.enabled) { "Effect already enabled or control unavailable." }
            effect.enable(0)
            confirmReading(effect = effect, depth = 0)
        } catch (error: RuntimeException) {
            fail(message = error.message ?: error.javaClass.simpleName)
        }
    }

    fun depth(
        value: Int,
    ) {
        val current = state.value
        if (!current.labProbe.awakened || current.finishing || failed) return
        val depth = value.coerceIn(0, 100)
        if (depth > 0 && current.mixPeakThresholdMb != null) {
            val run = current.runId ?: return
            checkMixMonitor(runId = run)
            if (!state.value.mixReadyForBoost) return
        }
        if (depth == current.labProbe.depth) return
        event(name = "EXTERNAL_ATTACHMENT_DEPTH", details = "depth=$depth")
        val effect = handle ?: return
        try {
            val trial = state.value.spotifyTrial
            if (trial != null && !verifyRoute(expected = trial.expectedRoute)) {
                return
            }
            val actual = effect.read()
            check(actual.controllable && actual.enabled) { "Native effect control or enabled state was lost." }
            effect.setDepth(depth)
            confirmReading(effect = effect, depth = depth)
        } catch (error: RuntimeException) {
            fail(message = error.message ?: error.javaClass.simpleName)
        }
    }

    fun verifyRoute(
        expected: String,
    ): Boolean {
        if (route() == expected) return true
        observationEnded(reason = "route_changed")
        return false
    }

    fun onMixPeak(
        runId: String,
        revision: Long,
        peakMb: Int,
    ) {
        val current = state.value
        val probe = current.labProbe
        val threshold = current.mixPeakThresholdMb ?: return
        if (current.runId != runId || current.finishing || !probe.awakened || probe.measurementRevision != revision) {
            return
        }
        val now = elapsed()
        // A late callback cannot revive a boosted run after its reading deadline expired.
        if (probe.depth > 0 && !hasFreshMixPeak(now = now)) {
            stopForLostMixMonitor()
            return
        }
        lastMixPeakAt = now
        mutable.value = current.copy(mixReadyForBoost = peakMb < threshold)
        if (probe.depth == 0 || peakMb < threshold) return
        mutable.value = state.value.copy(message = "Mix peak reached the diagnostic stop threshold. Test stopped.")
        event(
            name = "EXTERNAL_ATTACHMENT_INVALIDATED",
            details = "reason=native_mix_headroom peak_mb=$peakMb depth=${probe.depth}",
        )
        finish(reason = "native_mix_headroom")
    }

    fun checkMixMonitor(
        runId: String,
    ) {
        val current = state.value
        if (current.runId != runId || current.finishing || current.mixPeakThresholdMb == null ||
            hasFreshMixPeak(now = elapsed())
        ) {
            return
        }
        if (current.labProbe.awakened && current.labProbe.depth > 0) {
            stopForLostMixMonitor()
        } else if (current.mixReadyForBoost) {
            mutable.value = current.copy(mixReadyForBoost = false)
        }
    }

    fun onMixCaptureEnded(
        runId: String,
    ) {
        if (state.value.runId != runId || state.value.finishing) return
        lastMixPeakAt = null
        checkMixMonitor(runId = runId)
    }

    private fun hasFreshMixPeak(
        now: Long,
    ): Boolean {
        return lastMixPeakAt?.let { now - it in 0L until MIX_PEAK_TIMEOUT_MS } == true
    }

    private fun stopForLostMixMonitor() {
        val current = state.value
        mutable.value = current.copy(message = "Live mix peak monitoring was lost. Test stopped.")
        event(
            name = "EXTERNAL_ATTACHMENT_INVALIDATED",
            details = "reason=native_mix_monitor_lost depth=${current.labProbe.depth}",
        )
        finish(reason = "native_mix_monitor_lost")
    }

    fun verify(
        confirmed: FixtureLease?,
    ) {
        val current = state.value
        if (current.finishing || current.lease == null) return
        if (confirmed != current.lease) {
            revoke(reason = "consent_changed")
        }
    }

    fun release() {
        if (state.value.finishing || !state.value.labProbe.requested) return
        if (!closeHandle()) {
            fail(message = "Effect cleanup failed.")
            return
        }
        val current = state.value
        mutable.value = current.copy(
            isolatedChainConfirmed = false,
            spotifyCandidate = current.spotifyCandidate.takeUnless { current.spotifyTrial != null },
            spotifyTrial = current.spotifyTrial?.copy(released = true),
            labProbe = current.labProbe.copy(depth = 0),
        )
    }

    fun recordCheckpoint(
        revision: Long,
        details: String,
    ) {
        val current = state.value
        val session = current.sessionId ?: return
        if (current.finishing || revision != current.labProbe.measurementRevision || failed) return
        if (current.spotifyTrial?.released == false && !current.isolatedChainConfirmed) return
        event(
            name = "EXTERNAL_ATTACHMENT_CHECKPOINT",
            details = "checkpoint=${++checkpoint} session=$session " +
                "awakened=${current.labProbe.awakened} depth=${current.labProbe.depth} revision=$revision $details",
        )
    }

    fun observationEnded(
        reason: String,
    ) {
        mutable.value = state.value.copy(candidate = null, spotifyCandidate = null)
        finish(reason = reason)
    }

    fun finish(
        reason: String = "user",
    ) {
        val current = state.value
        val run = current.runId ?: return
        if (current.finishing) return
        mutable.value = current.copy(
            finishing = true,
            candidate = current.candidate.takeUnless { current.fixtureHome },
            spotifyCandidate = current.spotifyCandidate.takeUnless { current.spotifyTrial != null },
            message = current.message ?: if (current.spotifyTrial != null) {
                "Spotify test ended ($reason)."
            } else {
                null
            },
        )
        val released = closeHandle()
        stopCapture { captureReleased ->
            val good = released && captureReleased && !cleanupFailed
            val status = when {
                failed || !good -> "failed"
                reason == "user" -> "completed"
                else -> "cancelled"
            }
            log(
                "EXTERNAL_ATTACHMENT_STOP",
                run,
                "terminal=true status=$status reason=$reason " +
                    "duration_ms=${elapsed() - startMs} resources_released=$good checkpoints=$checkpoint " +
                    "native_cleanup=${state.value.nativeCleanup} route=${route()}",
            )
            mutable.value = state.value.copy(
                runId = null,
                lease = null,
                spotifyTrial = null,
                finishing = false,
                isolatedChainConfirmed = false,
                fixtureHome = false,
                operatorSession = null,
            )
            unlock()
        }
    }

    private fun revoke(
        reason: String,
    ) {
        mutable.value = state.value.copy(candidate = null, message = "Fixture consent expired or was withdrawn.")
        finish(reason = reason)
    }

    private fun confirmReading(
        effect: ProbeEffect,
        depth: Int,
    ) {
        val actual = effect.read()
        check(actual.enabled && actual.controllable) { "Native effect is inactive or control is unavailable." }
        check(actual.dynamics?.discrepancies?.all { it.isEmpty() } == true) {
            "DynamicsProcessing readback differs from the requested configuration."
        }
        updateProbe {
            it.copy(depth = depth, attached = true, enableConfirmed = true, reading = actual)
        }
    }

    private fun fail(
        message: String,
    ) {
        failed = true
        mutable.value = state.value.copy(message = message)
        event(
            name = "EXTERNAL_ATTACHMENT_ERROR",
            details = "detail=\"${message.replace('"', '\'').replace('\n', ' ')}\"",
        )
        finish(reason = "effect_error")
    }

    private fun closeHandle(): Boolean {
        ++generation
        val effect = handle
        handle = null
        if (state.value.labProbe.requested) {
            updateProbe {
                it.copy(
                    requested = false,
                    attemptedSessionId = null,
                    attached = false,
                    enableConfirmed = false,
                    reading = null,
                )
            }
        }
        return try {
            if (effect != null) {
                val restorationVerified = effect.closeAndVerifyRestoration()
                val cleanup = if (restorationVerified) NativeCleanup.Restored else NativeCleanup.Unconfirmed
                mutable.value = state.value.copy(nativeCleanup = cleanup)
                event(name = "EXTERNAL_ATTACHMENT_RELEASE", details = "released=true")
            } else if (state.value.nativeCleanup == NativeCleanup.Pending) {
                mutable.value = state.value.copy(nativeCleanup = NativeCleanup.Unconfirmed)
            }
            true
        } catch (error: RuntimeException) {
            cleanupFailed = true
            mutable.value = state.value.copy(nativeCleanup = NativeCleanup.Failed)
            event(
                name = "EXTERNAL_ATTACHMENT_RELEASE",
                details = "released=false exception=${error.javaClass.simpleName}",
            )
            false
        }
    }

    private fun updateProbe(
        transform: (ProbeState) -> ProbeState,
    ) {
        val current = state.value
        mutable.value = current.copy(
            labProbe = transform(current.labProbe).copy(
                measurementRevision = current.labProbe.measurementRevision + 1,
            ),
            mixReadyForBoost = false,
        )
    }

    private fun event(
        name: String,
        details: String,
    ) {
        state.value.runId?.let {
            log(name, it, details)
        }
    }
}
