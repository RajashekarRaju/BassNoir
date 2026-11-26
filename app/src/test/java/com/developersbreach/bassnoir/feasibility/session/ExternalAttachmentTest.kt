package com.developersbreach.bassnoir.feasibility.session

import com.developersbreach.bassnoir.audio.engine.DynamicsReading
import com.developersbreach.bassnoir.audio.engine.EffectReading
import com.developersbreach.bassnoir.audio.engine.ProbeEffect
import com.developersbreach.bassnoir.feasibility.probe.ToneAmplitude
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalAttachmentTest {
    private val lease = FixtureLease(7, 31, "fixture-generation", ToneAmplitude.FULL)
    private val open = SessionAnnouncement(AnnouncementAction.OPEN, AnnouncementDelivery.PACKAGE_TARGETED,
        1000, 7, FIXTURE_PACKAGE, 0, FIXTURE_PACKAGE, 31, SenderIdentity.VERIFIED_MATCH, AnnouncementResult.OPENED)

    private class Effect : ProbeEffect {
        var enabled = false
        var controlled = true
        var releases = 0
        val depths = mutableListOf<Int>()
        override fun enable(depth: Int) { enabled = true; setDepth(depth) }
        override fun setDepth(depth: Int) { depths += depth }
        override fun read() = EffectReading(enabled, controlled, true,
            dynamics = DynamicsReading(emptyList(), discrepancies = emptyList()))
        override fun close() { releases++ }
    }

    private class Harness {
        val effect = Effect()
        val sessions = mutableListOf<Int>()
        val events = mutableListOf<Pair<String, String>>()
        var busy = false
        var unlocked = 0
        var failAttach = false
        lateinit var changed: (Boolean) -> Unit
        val lab = ExternalAttachment(
            reserve = { !busy }, unlock = { unlocked++ },
            attach = { session, callback ->
                sessions += session
                changed = callback
                check(!failAttach) { "constructor failure" }
                effect
            },
            log = { name, _, details -> events += name to details },
            route = { "expected:speaker" }, elapsed = { 42L },
            stopCapture = { completed -> completed(true) }
        )
    }

    @Test fun openAloneCannotAttachAndPreflightRequiresSeparateAction() {
        val h = Harness()
        h.lab.onAnnouncement(open)
        h.lab.confirmIsolation()
        h.lab.startEffect(lease)
        assertTrue(h.sessions.isEmpty())
        h.lab.authorize(open, lease)
        h.lab.startEffect(lease)
        assertTrue(h.sessions.isEmpty())
        h.lab.confirmIsolation()
        h.lab.startEffect(lease)
        assertEquals(listOf(7), h.sessions)
        assertEquals(listOf(0), h.effect.depths)
        assertTrue(h.lab.state.value.labProbe.awakened)
    }

    @Test fun provenanceInvalidIdsAndConflictingOperationsNeverReserve() {
        val h = Harness()
        for (invalid in listOf(open.copy(sessionId = 0), open.copy(sessionId = null),
            open.copy(identity = SenderIdentity.UNAVAILABLE), open.copy(reportedPackage = "other"),
            open.copy(delivery = AnnouncementDelivery.IMPLICIT))) {
            h.lab.onAnnouncement(invalid)
            assertNull(h.lab.state.value.candidate)
        }
        h.lab.onAnnouncement(open)
        h.busy = true
        h.lab.authorize(open, lease)
        assertNull(h.lab.state.value.lease)
        h.busy = false
        h.lab.authorize(open, lease.copy(uid = 22))
        assertNull(h.lab.state.value.lease)
        assertTrue(h.sessions.isEmpty())
    }

    @Test fun freshnessAndRecreationRequireNewAuthorization() {
        val h = Harness()
        h.lab.onAnnouncement(open)
        h.lab.authorize(open, lease)
        h.lab.confirmIsolation()
        h.lab.startEffect(lease.copy(generation = "changed"))
        assertTrue(h.sessions.isEmpty())
        assertNull(h.lab.state.value.candidate)
        val next = open.copy(sessionId = 8)
        h.lab.onAnnouncement(next)
        h.lab.startEffect(lease.copy(sessionId = 8))
        assertTrue(h.sessions.isEmpty())
    }

    @Test fun controlLossAndRepeatedCleanupReleaseExactlyOnce() {
        val h = Harness()
        h.lab.onAnnouncement(open)
        h.lab.authorize(open, lease)
        h.lab.confirmIsolation()
        h.lab.startEffect(lease)
        h.lab.startEffect(lease)
        h.lab.depth(50)
        assertEquals(listOf(0, 50), h.effect.depths)
        h.changed(true)
        h.lab.finish()
        h.changed(true)
        assertEquals(listOf(7), h.sessions)
        assertEquals(1, h.effect.releases)
        assertEquals(1, h.unlocked)
        assertFalse(h.lab.state.value.labProbe.requested)
        assertFalse(h.lab.state.value.labProbe.awakened)
    }

    @Test fun controlUnavailableAndConstructorFailureReportFailureWithoutFallback() {
        for (failAttach in listOf(false, true)) {
            val h = Harness()
            h.failAttach = failAttach
            h.effect.controlled = false
            h.lab.onAnnouncement(open)
            h.lab.authorize(open, lease)
            h.lab.confirmIsolation()
            h.lab.startEffect(lease)
            assertEquals(listOf(7), h.sessions)
            assertFalse(h.lab.state.value.labProbe.awakened)
            assertEquals(if (failAttach) 0 else 1, h.effect.releases)
            assertTrue(h.events.last().second.contains("status=failed"))
        }
    }

    @Test fun closeReleasesAndStaleDepthCheckpointIsIgnored() {
        val h = Harness()
        h.lab.onAnnouncement(open)
        h.lab.authorize(open, lease)
        h.lab.confirmIsolation()
        h.lab.startEffect(lease)
        val previous = h.lab.state.value.labProbe.measurementRevision
        h.lab.depth(100)
        h.lab.recordCheckpoint(previous, "stale")
        assertFalse(h.events.any { it.first == "EXTERNAL_ATTACHMENT_CHECKPOINT" })
        h.lab.recordCheckpoint(h.lab.state.value.labProbe.measurementRevision, "current")
        assertTrue(h.events.single { it.first == "EXTERNAL_ATTACHMENT_CHECKPOINT" }.second.contains("depth=100"))
        val close = open.copy(action = AnnouncementAction.CLOSE, result = AnnouncementResult.CLOSED)
        h.lab.onAnnouncement(close.copy(senderUid = 32))
        assertTrue(h.lab.state.value.labProbe.awakened)
        h.lab.onAnnouncement(close)
        assertNull(h.lab.state.value.lease)
        assertNull(h.lab.state.value.candidate)
        assertEquals(1, h.effect.releases)
    }

    @Test fun deliberateReleaseRetainsCaptureButNewAttachRequiresFreshPreflight() {
        val h = Harness()
        h.lab.onAnnouncement(open)
        h.lab.authorize(open, lease)
        h.lab.confirmIsolation()
        h.lab.startEffect(lease)
        h.lab.release()
        h.lab.startEffect(lease)
        assertEquals(listOf(7), h.sessions)
        assertEquals(1, h.effect.releases)
        assertEquals(lease, h.lab.state.value.lease)
        h.lab.observationEnded("observation_stopped")
        assertNull(h.lab.state.value.lease)
        assertEquals(1, h.unlocked)
    }
}
