package com.developersbreach.bassnoir.feasibility.session

import com.developersbreach.bassnoir.audio.engine.ProbeEffect
import com.developersbreach.bassnoir.audio.engine.ProbeEngine
import com.developersbreach.bassnoir.audio.session.ProbeMode
import com.developersbreach.bassnoir.feasibility.probe.ProbeState
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class ExternalAttachmentState(
    val candidate: SessionAnnouncement? = null,
    val lease: FixtureLease? = null,
    val runId: String? = null,
    val isolatedChainConfirmed: Boolean = false,
    val labProbe: ProbeState = ProbeState(engine = ProbeEngine.DYNAMICS_PROCESSING, mode = ProbeMode.GLOBAL, depth = 0),
    val message: String? = null,
    val finishing: Boolean = false
)

// The test session and the mix measurement target are intentionally separate.
internal class ExternalAttachment(
    private val reserve: () -> Boolean,
    private val unlock: () -> Unit,
    private val attach: (Int, (Boolean) -> Unit) -> ProbeEffect,
    private val log: (String, String, String) -> Unit,
    private val route: () -> String,
    private val elapsed: () -> Long,
    private val stopCapture: ((Boolean) -> Unit) -> Unit
) {
    private val mutable = MutableStateFlow(ExternalAttachmentState())
    val state = mutable.asStateFlow()
    private var handle: ProbeEffect? = null
    private var generation = 0L
    private var startMs = 0L
    private var checkpoint = 0
    private var failed = false
    private var cleanupFailed = false

    fun onAnnouncement(event: SessionAnnouncement) {
        val current = state.value
        if (event.reportedPackage != FIXTURE_PACKAGE || event.senderPackage != FIXTURE_PACKAGE ||
            event.identity != SenderIdentity.VERIFIED_MATCH || event.senderUid == null ||
            event.delivery != AnnouncementDelivery.PACKAGE_TARGETED || (event.sessionId ?: 0) <= 0) return
        when {
            event.result == AnnouncementResult.OPENED -> {
                if (current.runId != null && event.sessionId != current.lease?.sessionId) finish("candidate_replaced")
                mutable.value = state.value.copy(candidate = event)
            }
            event.action == AnnouncementAction.CLOSE &&
                event.result in setOf(AnnouncementResult.CLOSED, AnnouncementResult.UNMATCHED_CLOSE) &&
                current.candidate?.sessionId == event.sessionId && current.candidate?.senderUid == event.senderUid -> {
                mutable.value = current.copy(candidate = null)
                finish("fixture_close")
            }
        }
    }

    fun authorize(candidate: SessionAnnouncement, lease: FixtureLease?) {
        val current = state.value
        if (current.runId != null || current.candidate != candidate) return
        if (lease == null || lease.sessionId <= 0 || lease.sessionId != candidate.sessionId ||
            lease.uid != candidate.senderUid || !reserve()) {
            mutable.value = current.copy(message = "Fixture consent is unavailable or the probe is busy.")
            return
        }
        val id = UUID.randomUUID().toString()
        startMs = elapsed()
        checkpoint = 0
        failed = false
        cleanupFailed = false
        mutable.value = current.copy(lease = lease, runId = id, message = null,
            labProbe = current.labProbe.copy(depth = 0, playingAmplitude = lease.amplitude,
                measurementRevision = current.labProbe.measurementRevision + 1))
        log("EXTERNAL_ATTACHMENT_START", id,
            "authorized_session=${lease.sessionId} package=$FIXTURE_PACKAGE sender_uid=${lease.uid} " +
                "provenance=verified_targeted_open owner_evidence=same_signature_fixture_binder " +
                "user_authorized=true pcm_amplitude=${lease.amplitude} route=${route()}")
    }

    fun confirmIsolation() {
        val current = state.value
        if (current.lease == null || current.finishing || current.labProbe.requested || failed) return
        mutable.value = current.copy(isolatedChainConfirmed = true)
        event("EXTERNAL_ATTACHMENT_PREFLIGHT", "chain_check=operator_confirmed session=${current.lease.sessionId}")
    }

    fun startEffect(confirmed: FixtureLease?) {
        val current = state.value
        val lease = current.lease ?: return
        if (current.finishing || current.labProbe.requested || !current.isolatedChainConfirmed || failed) return
        if (confirmed != lease || lease.sessionId <= 0) {
            revoke("consent_changed")
            return
        }
        val attempt = ++generation
        updateProbe { it.copy(requested = true, attemptedSessionId = lease.sessionId, depth = 0) }
        event("EXTERNAL_ATTACHMENT_ATTEMPT", "session=${lease.sessionId} depth=0")
        try {
            val effect = attach(lease.sessionId) { interrupted ->
                if (generation == attempt && interrupted) fail("Native effect control or enabled state was lost.")
            }
            if (generation != attempt) {
                effect.close()
                return
            }
            handle = effect
            val initial = effect.read()
            check(initial.controllable && !initial.enabled) { "Effect already enabled or control unavailable." }
            effect.enable(0)
            confirmReading(effect)
        } catch (error: RuntimeException) {
            fail(error.message ?: error.javaClass.simpleName)
        }
    }

    fun depth(value: Int) {
        if (state.value.lease == null || !state.value.labProbe.awakened || state.value.finishing || failed) return
        val depth = value.coerceIn(0, 100)
        if (depth == state.value.labProbe.depth) return
        updateProbe { it.copy(depth = depth) }
        event("EXTERNAL_ATTACHMENT_DEPTH", "depth=$depth")
        val effect = handle ?: return
        try {
            effect.setDepth(depth)
            confirmReading(effect)
        } catch (error: RuntimeException) {
            fail(error.message ?: error.javaClass.simpleName)
        }
    }

    fun verify(confirmed: FixtureLease?) {
        val current = state.value
        if (current.finishing || current.lease == null) return
        if (confirmed != current.lease) revoke("consent_changed")
    }

    fun release() {
        if (state.value.finishing || !state.value.labProbe.requested) return
        if (!closeHandle()) fail("Effect cleanup failed.")
        mutable.value = state.value.copy(isolatedChainConfirmed = false, labProbe = state.value.labProbe.copy(depth = 0))
    }

    fun recordCheckpoint(revision: Long, details: String) {
        val current = state.value
        if (current.finishing || current.lease == null || revision != current.labProbe.measurementRevision || failed) return
        event("EXTERNAL_ATTACHMENT_CHECKPOINT", "checkpoint=${++checkpoint} session=${current.lease.sessionId} " +
            "awakened=${current.labProbe.awakened} depth=${current.labProbe.depth} revision=$revision $details")
    }

    fun observationEnded(reason: String) {
        mutable.value = state.value.copy(candidate = null)
        finish(reason)
    }

    fun finish(reason: String = "user") {
        val current = state.value
        val run = current.runId ?: return
        if (current.finishing) return
        mutable.value = current.copy(finishing = true)
        val released = closeHandle()
        stopCapture { captureReleased ->
            val good = released && captureReleased && !cleanupFailed
            val status = when {
                failed || !good -> "failed"
                reason == "user" -> "completed"
                else -> "cancelled"
            }
            log("EXTERNAL_ATTACHMENT_STOP", run, "terminal=true status=$status reason=$reason " +
                "duration_ms=${elapsed() - startMs} resources_released=$good checkpoints=$checkpoint route=${route()}")
            mutable.value = state.value.copy(runId = null, lease = null, finishing = false, isolatedChainConfirmed = false)
            unlock()
        }
    }

    private fun revoke(reason: String) {
        mutable.value = state.value.copy(candidate = null, message = "Fixture consent expired or was withdrawn.")
        finish(reason)
    }

    private fun confirmReading(effect: ProbeEffect) {
        val actual = effect.read()
        check(actual.enabled && actual.controllable) { "Native effect is inactive or control is unavailable." }
        check(actual.dynamics?.discrepancies?.all { it.isEmpty() } == true) {
            "DynamicsProcessing readback differs from the requested configuration."
        }
        updateProbe { it.copy(attached = true, enableConfirmed = true, reading = actual) }
    }

    private fun fail(message: String) {
        failed = true
        mutable.value = state.value.copy(message = message)
        event("EXTERNAL_ATTACHMENT_ERROR", "detail=\"${message.replace('"', '\'').replace('\n', ' ')}\"")
        finish("effect_error")
    }

    private fun closeHandle(): Boolean {
        ++generation
        val effect = handle
        handle = null
        if (state.value.labProbe.requested) {
            updateProbe { it.copy(requested = false, attemptedSessionId = null, attached = false,
                enableConfirmed = false, reading = null) }
        }
        return try {
            effect?.close()
            if (effect != null) event("EXTERNAL_ATTACHMENT_RELEASE", "released=true")
            true
        } catch (error: RuntimeException) {
            cleanupFailed = true
            event("EXTERNAL_ATTACHMENT_RELEASE", "released=false exception=${error.javaClass.simpleName}")
            false
        }
    }

    private fun updateProbe(transform: (ProbeState) -> ProbeState) {
        val current = state.value
        mutable.value = current.copy(labProbe = transform(current.labProbe)
            .copy(measurementRevision = current.labProbe.measurementRevision + 1))
    }

    private fun event(name: String, details: String) {
        state.value.runId?.let { log(name, it, details) }
    }
}
