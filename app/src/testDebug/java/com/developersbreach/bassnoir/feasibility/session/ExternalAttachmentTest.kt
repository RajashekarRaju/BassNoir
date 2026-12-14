package com.developersbreach.bassnoir.feasibility.session

import com.developersbreach.bassnoir.audio.engine.DynamicsReading
import com.developersbreach.bassnoir.audio.engine.EffectReading
import com.developersbreach.bassnoir.audio.engine.ProbeEffect
import com.developersbreach.bassnoir.feasibility.probe.ToneAmplitude
import com.developersbreach.bassnoir.production.domain.ExpectedRoute
import com.developersbreach.bassnoir.production.domain.PlaybackFailure
import com.developersbreach.bassnoir.production.domain.PlaybackIntent
import com.developersbreach.bassnoir.production.domain.PlaybackStatus
import com.developersbreach.bassnoir.production.domain.PlaybackStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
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
        var failRelease = false
        var rejectDepthReadback = false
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
                dynamics = DynamicsReading(
                    channels = emptyList(),
                    discrepancies = if (rejectDepthReadback && depths.lastOrNull() == 50) {
                        listOf(listOf("gain mismatch"))
                    } else {
                        emptyList()
                    },
                ),
            )
        }

        override fun close() {
            releases++
            check(!failRelease) { "release failed" }
        }

        override fun closeAndVerifyRestoration(): Boolean {
            close()
            return controlled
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
        val runId: String get() = requireNotNull(lab.state.value.runId)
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

        fun peak(
            peakMb: Int = -600,
            revision: Long = lab.state.value.labProbe.measurementRevision,
            runId: String = this.runId,
        ) {
            lab.onMixPeak(runId = runId, revision = revision, peakMb = peakMb)
        }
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
    fun terminalStateDistinguishesRestoredUnconfirmedAndFailedCleanup() {
        for (expected in listOf(NativeCleanup.Restored, NativeCleanup.Unconfirmed, NativeCleanup.Failed)) {
            val h = startSpotify()
            assertEquals(NativeCleanup.Pending, h.lab.state.value.nativeCleanup)
            h.effect.controlled = expected != NativeCleanup.Unconfirmed
            h.effect.failRelease = expected == NativeCleanup.Failed
            h.lab.finish()
            assertNull(h.lab.state.value.runId)
            assertFalse(h.lab.state.value.labProbe.awakened)
            assertEquals(expected, h.lab.state.value.nativeCleanup)
            assertEquals(1, h.effect.releases)
        }
    }

    @Test
    fun depthWithMismatchedNativeReadbackIsNeverPublishedAsApplied() {
        val h = startSpotify()
        h.effect.rejectDepthReadback = true
        h.peak()
        h.lab.depth(50)
        assertEquals(listOf(0, 50), h.effect.depths)
        assertEquals(0, h.lab.state.value.labProbe.depth)
        assertFalse(h.lab.state.value.labProbe.awakened)
        assertNull(h.lab.state.value.runId)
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
        h.peak(peakMb = 20)
        assertTrue(h.lab.state.value.labProbe.awakened)
        h.lab.depth(50)
        assertEquals(listOf(0), h.effect.depths)
        h.peak()
        h.lab.depth(50)
        val revision = h.lab.state.value.labProbe.measurementRevision
        h.peak(peakMb = 20, revision = revision - 1)
        h.peak(peakMb = -1, revision = revision)
        assertTrue(h.lab.state.value.labProbe.awakened)
        h.peak(peakMb = 0, revision = revision)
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
    fun boostRequiresFreshPeakForTheCurrentRunAndDepthRevision() {
        val h = startSpotify()
        val neutralRevision = h.lab.state.value.labProbe.measurementRevision
        h.peak(runId = "other run")
        h.lab.depth(50)
        h.peak()
        h.now += MIX_PEAK_TIMEOUT_MS
        h.lab.depth(50)
        assertEquals(listOf(0), h.effect.depths)
        h.peak()
        h.lab.depth(50)
        h.peak(revision = neutralRevision)
        h.lab.depth(75)
        assertEquals(listOf(0, 50), h.effect.depths)
        h.peak()
        h.lab.depth(75)
        assertEquals(listOf(0, 50, 75), h.effect.depths)
        h.lab.depth(0)
        assertEquals(listOf(0, 50, 75, 0), h.effect.depths)
    }

    @Test
    fun lossOfMonitoringStopsBoostAndConsumesAuthorization() {
        val losses: List<(Harness) -> Unit> = listOf(
            { it.lab.checkMixMonitor(it.runId) },
            { it.peak() },
            { it.lab.onMixCaptureEnded(it.runId) },
        )
        for (loseMonitor in losses) {
            val h = startSpotify()
            h.peak()
            h.lab.depth(50)
            h.now += MIX_PEAK_TIMEOUT_MS
            loseMonitor(h)
            h.lab.startSpotifyEffect()
            assertEquals(listOf(19), h.sessions)
            assertNull(h.lab.state.value.runId)
            assertEquals(1, h.effect.releases)
            val terminal = h.events.last().second
            assertTrue(terminal.contains("reason=native_mix_monitor_lost"))
        }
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
        h.peak(peakMb = -301)
        h.lab.depth(50)
        val revision = h.lab.state.value.labProbe.measurementRevision
        h.peak(peakMb = 100, revision = revision - 1)
        h.peak(peakMb = -301, revision = revision)
        assertEquals(0, h.effect.releases)
        h.peak(peakMb = -300, revision = revision)
        assertEquals(1, h.effect.releases)
    }

    @Test
    fun fixtureHomeUsesNeutralAttachLiveDepthReadbackAndVerifiedDormancy() {
        runTest {
            val h = Harness()
            val store = fixtureHome(h = h, scope = backgroundScope)
            store.dispatch(PlaybackIntent.Toggle)
            runCurrent()
            assertEquals(PlaybackStatus.Awakened, store.state.value.status)
            assertEquals(0, store.state.value.processing.actualDepth)
            assertEquals(listOf(lease.sessionId), h.sessions)

            store.dispatch(PlaybackIntent.SetDepth(depth = 40))
            runCurrent()
            assertEquals(40, store.state.value.requestedDepth)
            assertEquals(0, store.state.value.processing.actualDepth)
            h.peak()
            runCurrent()
            assertEquals(40, store.state.value.processing.actualDepth)
            assertEquals(listOf(0, 40), h.effect.depths)

            store.dispatch(PlaybackIntent.Toggle)
            runCurrent()
            assertEquals(PlaybackStatus.Dormant, store.state.value.status)
            assertEquals(NativeCleanup.Restored, h.lab.state.value.nativeCleanup)
            assertNull(h.lab.state.value.candidate)
            assertEquals(1, h.effect.releases)
        }
    }

    @Test
    fun fixtureHomeNeverClaimsDormancyWhenRestoreIsUnconfirmed() {
        runTest {
            val h = Harness()
            val store = fixtureHome(h = h, scope = backgroundScope)
            store.dispatch(PlaybackIntent.Toggle)
            runCurrent()
            h.effect.controlled = false
            store.dispatch(PlaybackIntent.Toggle)
            runCurrent()
            assertEquals(PlaybackStatus.Interrupted, store.state.value.status)
            assertEquals(PlaybackFailure.ReleaseFailed, store.state.value.processing.failure)
            store.dispatch(PlaybackIntent.Toggle)
            runCurrent()
            assertEquals(listOf(lease.sessionId), h.sessions)
        }
    }

    @Test
    fun operatorHomeUsesReferenceNeutralAttachAndStopsOnStaleHeadroom() {
        val h = Harness()
        h.lab.selectHeadroomProfile(HeadroomProfile.REFERENCE)
        h.lab.startOperatorSession(session = 19)
        assertEquals(listOf(19), h.sessions)
        assertEquals(0, h.lab.state.value.labProbe.depth)
        assertEquals(-300, h.lab.state.value.mixPeakThresholdMb)
        h.lab.depth(40)
        assertEquals(listOf(0), h.effect.depths)
        h.peak(peakMb = -301)
        h.lab.depth(40)
        assertEquals(listOf(0, 40), h.effect.depths)
        h.lab.onMixCaptureEnded(runId = requireNotNull(h.lab.state.value.runId))
        assertFalse(h.lab.state.value.labProbe.awakened)
        assertEquals(NativeCleanup.Restored, h.lab.state.value.nativeCleanup)
        assertNull(h.lab.state.value.operatorSession)
    }

    @Test
    fun operatorHomeRejectsReattachmentAfterUnconfirmedCleanup() {
        val h = Harness()
        h.lab.startOperatorSession(session = 19)
        h.effect.controlled = false
        h.lab.finish()
        assertEquals(NativeCleanup.Unconfirmed, h.lab.state.value.nativeCleanup)
        val result = runCatching { h.lab.startOperatorSession(session = 19) }
        assertTrue(result.isFailure)
        assertEquals(listOf(19), h.sessions)
    }

    private fun fixtureHome(
        h: Harness,
        scope: CoroutineScope,
    ): PlaybackStore {
        h.lab.onAnnouncement(open)
        h.lab.authorize(open, lease)
        assertFalse(h.lab.armFixtureHome())
        h.lab.confirmIsolation()
        assertTrue(h.lab.armFixtureHome())
        val backend = FixtureHomeBackend(
            attachment = h.lab,
            scope = scope,
            confirm = { lease },
            routeAtArm = h.mediaRoute,
            armed = h.lab.state.value,
            expectedRoute = MutableStateFlow(ExpectedRoute.Unknown),
        )
        return PlaybackStore(backend = backend, scope = scope)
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
