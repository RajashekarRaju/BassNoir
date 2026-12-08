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

    private val lease = FixtureLease(
        sessionId = 7,
        uid = 31,
        generation = "fixture-generation",
        amplitude = ToneAmplitude.FULL,
    )
    private val open = SessionAnnouncement(
        action = AnnouncementAction.OPEN,
        delivery = AnnouncementDelivery.PACKAGE_TARGETED,
        receivedAtMs = 1000,
        sessionId = 7,
        reportedPackage = FIXTURE_PACKAGE,
        contentType = 0,
        senderPackage = FIXTURE_PACKAGE,
        senderUid = 31,
        identity = SenderIdentity.VERIFIED_MATCH,
        result = AnnouncementResult.OPENED,
    )
    private val spotify = open.copy(
        sessionId = 19,
        reportedPackage = SPOTIFY_PACKAGE,
        delivery = AnnouncementDelivery.IMPLICIT,
        senderPackage = null,
        senderUid = null,
        identity = SenderIdentity.UNAVAILABLE,
    )

    private class Effect : ProbeEffect {

        var enabled = false
        var controlled = true
        var releases = 0
        val depths = mutableListOf<Int>()

        override fun enable(
            depth: Int,
        ) {
            enabled = true
            setDepth(depth = depth)
        }

        override fun setDepth(
            depth: Int,
        ) {
            depths += depth
        }

        override fun read(): EffectReading {
            return EffectReading(
                enabled = enabled,
                controllable = controlled,
                adjustable = true,
                dynamics = DynamicsReading(channels = emptyList(), discrepancies = emptyList()),
            )
        }

        override fun close() {
            releases++
        }
    }

    private class Harness {

        val effect = Effect()
        val sessions = mutableListOf<Int>()
        val events = mutableListOf<Pair<String, String>>()
        var busy = false
        var unlocked = 0
        var failAttach = false
        var now = 42L
        var mediaRoute = "expected:speaker"
        lateinit var changed: (Boolean) -> Unit
        val lab = ExternalAttachment(
            reserve = { !busy },
            unlock = { unlocked++ },
            attach = { session, callback ->
                sessions += session
                changed = callback
                check(!failAttach) { "constructor failure" }
                effect
            },
            log = { name, _, details -> events += name to details },
            route = { mediaRoute },
            elapsed = { now },
            stopCapture = { completed ->
                completed(true)
            },
        )
    }

    @Test
    fun openAloneCannotAttachAndPreflightRequiresSeparateAction() {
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

    @Test
    fun provenanceInvalidIdsAndConflictingOperationsNeverReserve() {
        val h = Harness()
        for (invalid in listOf(
            open.copy(sessionId = 0),
            open.copy(sessionId = null),
            open.copy(identity = SenderIdentity.UNAVAILABLE),
            open.copy(reportedPackage = "other"),
            open.copy(delivery = AnnouncementDelivery.IMPLICIT),
        )) {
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

    @Test
    fun freshnessAndRecreationRequireNewAuthorization() {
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

    @Test
    fun controlLossAndRepeatedCleanupReleaseExactlyOnce() {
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

    @Test
    fun controlUnavailableAndConstructorFailureReportFailureWithoutFallback() {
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
            assertTrue(
                h.events
                    .last()
                    .second
                    .contains("status=failed"),
            )
        }
    }

    @Test
    fun closeReleasesAndStaleDepthCheckpointIsIgnored() {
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
        assertTrue(
            h.events
                .single { it.first == "EXTERNAL_ATTACHMENT_CHECKPOINT" }
                .second
                .contains("depth=100"),
        )
        val close = open.copy(action = AnnouncementAction.CLOSE, result = AnnouncementResult.CLOSED)
        h.lab.onAnnouncement(close.copy(senderUid = 32))
        assertTrue(h.lab.state.value.labProbe.awakened)
        h.lab.onAnnouncement(close)
        assertNull(h.lab.state.value.lease)
        assertNull(h.lab.state.value.candidate)
        assertEquals(1, h.effect.releases)
    }

    @Test
    fun deliberateReleaseRetainsCaptureButNewAttachRequiresFreshPreflight() {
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

    @Test
    fun spotifyRequiresItsOwnAuthorizationAndTwoDeliberatePreflightActions() {
        val h = Harness()
        h.lab.onAnnouncement(spotify)
        val candidate = requireNotNull(h.lab.state.value.spotifyCandidate)
        h.lab.authorize(spotify, lease.copy(sessionId = 19))
        h.lab.confirmIsolation()
        h.lab.startEffect(lease.copy(sessionId = 19))
        h.lab.startSpotifyEffect()
        assertNull(h.lab.state.value.runId)
        h.lab.authorizeSpotify(candidate)
        h.lab.confirmIsolation()
        h.lab.startSpotifyEffect()
        assertTrue(h.sessions.isEmpty())
        h.lab.confirmSpotifyPreflight()
        assertTrue(h.sessions.isEmpty())
        h.lab.startSpotifyEffect()
        assertEquals(listOf(19), h.sessions)
        assertEquals(listOf(0), h.effect.depths)
        assertTrue(h.lab.state.value.labProbe.awakened)
        assertTrue(
            h.events.any {
                it.second.contains("stage=repeat_immediately_before_attach")
            },
        )
    }

    @Test
    fun spotifyRejectsInvalidStaleAndPreviousObservationCandidates() {
        val h = Harness()
        listOf(
            spotify.copy(sessionId = 0),
            spotify.copy(sessionId = -1),
            spotify.copy(sessionId = null),
            spotify.copy(senderPackage = "other", identity = SenderIdentity.INCONSISTENT),
            spotify.copy(delivery = AnnouncementDelivery.PACKAGE_TARGETED),
            spotify.copy(result = AnnouncementResult.PACKAGE_CONFLICT),
            spotify.copy(result = AnnouncementResult.DUPLICATE),
        ).forEach(h.lab::onAnnouncement)
        assertNull(h.lab.state.value.spotifyCandidate)
        h.lab.onAnnouncement(spotify)
        val previous = requireNotNull(h.lab.state.value.spotifyCandidate)
        h.now += 300_001L
        h.lab.authorizeSpotify(previous)
        assertNull(h.lab.state.value.runId)
        h.lab.observationEnded("activity_stopped")
        h.lab.onAnnouncement(spotify)
        h.lab.authorizeSpotify(previous)
        assertNull(h.lab.state.value.runId)
        h.lab.authorizeSpotify(requireNotNull(h.lab.state.value.spotifyCandidate))
        h.lab.confirmSpotifyPreflight()
        h.now += 300_001L
        h.lab.startSpotifyEffect()
        assertTrue(h.sessions.isEmpty())
        assertNull(h.lab.state.value.runId)
    }

    @Test
    fun spotifySharesReservationButFixtureEventsCannotCancelIt() {
        val h = Harness()
        h.lab.onAnnouncement(spotify)
        h.lab.onAnnouncement(open)
        val candidate = requireNotNull(h.lab.state.value.spotifyCandidate)
        h.busy = true
        h.lab.authorizeSpotify(candidate)
        assertNull(h.lab.state.value.runId)
        h.busy = false
        h.lab.authorize(open, lease)
        h.lab.authorizeSpotify(candidate)
        assertEquals(lease, h.lab.state.value.lease)
        assertNull(h.lab.state.value.spotifyTrial)
        h.lab.finish()
        h.lab.authorizeSpotify(candidate)
        h.lab.onAnnouncement(open.copy(sessionId = 8))
        h.lab.onAnnouncement(
            open.copy(sessionId = 8, action = AnnouncementAction.CLOSE, result = AnnouncementResult.CLOSED),
        )
        assertEquals(19, h.lab.state.value.sessionId)
    }

    @Test
    fun spotifyReleaseConsumesAuthorizationAndKeepsPostReleaseCapture() {
        val h = startSpotify()
        h.lab.release()
        h.lab.startSpotifyEffect()
        assertEquals(listOf(19), h.sessions)
        assertEquals(1, h.effect.releases)
        assertTrue(
            h.lab.state.value.spotifyTrial
                ?.released == true,
        )
        assertNull(h.lab.state.value.spotifyCandidate)
        h.lab.recordCheckpoint(h.lab.state.value.labProbe.measurementRevision, "global_fft=unavailable")
        assertTrue(
            h.events
                .last()
                .second
                .contains("awakened=false depth=0"),
        )
        h.lab.finish()
        h.lab.onAnnouncement(spotify.copy(result = AnnouncementResult.DUPLICATE))
        assertNull(h.lab.state.value.spotifyCandidate)
    }

    @Test
    fun spotifyInvalidationClosesExactlyOnceAndNeverReattaches() {
        val invalidations: List<Pair<String, (Harness) -> Unit>> = listOf(
            "spotify_close" to
                {
                    it.lab.onAnnouncement(
                        spotify.copy(action = AnnouncementAction.CLOSE, result = AnnouncementResult.CLOSED),
                    )
                },
            "spotify_candidate_replaced" to {
                it.lab.onAnnouncement(spotify.copy(sessionId = 23))
            },
            "observation_stopped" to {
                it.lab.observationEnded("observation_stopped")
            },
            "spotify_history_cleared" to { it.lab.clearSpotifyHistory() },
            "route_changed" to {
                it.mediaRoute = "expected:bluetooth_a2dp"
                it.lab.verifyRoute("expected:speaker")
            },
            "effect_error" to {
                it.changed(true)
            },
        )
        for ((reason, invalidate) in invalidations) {
            val h = startSpotify()
            invalidate(h)
            h.lab.startSpotifyEffect()
            assertEquals(reason, listOf(19), h.sessions)
            assertEquals(reason, 1, h.effect.releases)
            assertNull(reason, h.lab.state.value.runId)
            assertTrue(
                reason,
                h.events
                    .last()
                    .second
                    .contains("reason=$reason"),
            )
        }
    }

    @Test
    fun spotifyConstructorFailureHasNoGlobalFallback() {
        val h = Harness()
        h.failAttach = true
        authorizeSpotify(h = h)
        h.lab.startSpotifyEffect()
        assertEquals(listOf(19), h.sessions)
        assertTrue(
            h.events
                .last()
                .second
                .contains("status=failed"),
        )
    }

    @Test
    fun spotifyReleaseOnFullScaleRequiresCurrentBoostedPeak() {
        val h = startSpotify()
        h.lab.onMixPeak(h.lab.state.value.labProbe.measurementRevision, 20)
        assertTrue(h.lab.state.value.labProbe.awakened)
        h.lab.depth(50)
        val revision = h.lab.state.value.labProbe.measurementRevision
        h.lab.onMixPeak(revision - 1, 20)
        h.lab.onMixPeak(revision, -1)
        assertTrue(h.lab.state.value.labProbe.awakened)
        h.lab.onMixPeak(revision, 0)
        h.lab.startSpotifyEffect()
        assertEquals(listOf(19), h.sessions)
        assertEquals(1, h.effect.releases)
        assertTrue(
            h.events
                .last()
                .second
                .contains("reason=native_mix_headroom"),
        )
    }

    @Test
    fun experimentalProfileIsLockedDuringRunAndSpotifyForcesReference() {
        val h = Harness()
        h.lab.selectHeadroomProfile(HeadroomProfile.FULL_MINUS_6)
        assertEquals(HeadroomProfile.FULL_MINUS_6, h.lab.state.value.headroomProfile)
        authorizeSpotify(h = h)
        assertEquals(HeadroomProfile.REFERENCE, h.lab.state.value.headroomProfile)
        h.lab.selectHeadroomProfile(HeadroomProfile.PARTIAL_MINUS_3)
        assertEquals(HeadroomProfile.REFERENCE, h.lab.state.value.headroomProfile)
        h.lab.finish()
    }

    @Test
    fun fixtureStressGuardUsesConservativeThresholdAndCurrentRevision() {
        val h = Harness()
        val stress = lease.copy(signal = "BASS_HEADROOM")
        h.lab.onAnnouncement(open)
        h.lab.authorize(open, stress)
        h.lab.confirmIsolation()
        h.lab.startEffect(stress)
        h.lab.depth(50)
        val revision = h.lab.state.value.labProbe.measurementRevision
        h.lab.onMixPeak(revision - 1, 100)
        h.lab.onMixPeak(revision, -301)
        assertEquals(0, h.effect.releases)
        h.lab.onMixPeak(revision, -300)
        assertEquals(1, h.effect.releases)
    }

    private fun startSpotify(): Harness {
        return Harness().also {
            authorizeSpotify(h = it)
            it.lab.startSpotifyEffect()
        }
    }

    private fun authorizeSpotify(
        h: Harness,
    ) {
        h.lab.onAnnouncement(spotify)
        h.lab.authorizeSpotify(requireNotNull(h.lab.state.value.spotifyCandidate))
        h.lab.confirmSpotifyPreflight()
    }
}
