package com.developersbreach.bassnoir.feasibility.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalSessionObserverTest {

    @Test
    fun malformedAndMissingExtrasAreDistinguishedWithoutRegisteringSessionZero() {
        val history = AnnouncementHistory()
        val cases = listOf(
            open.copy(session = null) to AnnouncementResult.MISSING_SESSION,
            open.copy(session = 0) to AnnouncementResult.INVALID_SESSION,
            open.copy(session = -12) to AnnouncementResult.INVALID_SESSION,
            open.copy(session = "42") to AnnouncementResult.INVALID_SESSION,
            open.copy(reportedPackage = null) to AnnouncementResult.MISSING_PACKAGE,
            open.copy(reportedPackage = "bad package") to AnnouncementResult.INVALID_PACKAGE,
            open.copy(content = "music") to AnnouncementResult.INVALID_CONTENT,
            open.copy(content = 99) to AnnouncementResult.INVALID_CONTENT,
            open.copy(unreadableExtras = true) to AnnouncementResult.UNREADABLE_EXTRAS,
        )
        for ((input, result) in cases) {
            assertEquals(
                result,
                history
                    .accept(input)
                    .result,
            )
        }
        assertEquals(
            AnnouncementResult.UNMATCHED_CLOSE,
            history
                .accept(close)
                .result,
        )
        assertEquals(
            AnnouncementResult.OPENED,
            history
                .accept(open.copy(content = null))
                .result,
        )
    }

    @Test
    fun identifiesVerifiedDeliveryUnavailableIdentityAndInconsistentDelivery() {
        val history = AnnouncementHistory()
        val mismatch = history.accept(open.copy(senderPackage = "android", senderUid = 1000))
        assertEquals(SenderIdentity.INCONSISTENT, mismatch.identity)
        assertEquals(AnnouncementResult.SENDER_MISMATCH, mismatch.result)
        val unavailable = history.accept(open.copy(senderPackage = null, senderUid = -1))
        assertEquals(SenderIdentity.UNAVAILABLE, unavailable.identity)
        assertEquals(AnnouncementResult.OPENED, unavailable.result)
        val matching = history.accept(close)
        assertEquals(SenderIdentity.VERIFIED_MATCH, matching.identity)
        assertEquals(AnnouncementResult.CLOSED, matching.result)
    }

    @Test
    fun handlesDuplicateOutOfOrderConflictingAndRecreatedSessionsSeparately() {
        val history = AnnouncementHistory()
        assertEquals(
            AnnouncementResult.UNMATCHED_CLOSE,
            history
                .accept(close)
                .result,
        )
        assertEquals(
            AnnouncementResult.OPENED,
            history
                .accept(open)
                .result,
        )
        assertEquals(
            AnnouncementResult.DUPLICATE,
            history
                .accept(open)
                .result,
        )
        assertEquals(
            AnnouncementResult.PACKAGE_CONFLICT,
            history
                .accept(open.copy(reportedPackage = "com.example.other", senderPackage = null))
                .result,
        )
        assertEquals(
            AnnouncementResult.CLOSED,
            history
                .accept(close)
                .result,
        )
        assertEquals(
            AnnouncementResult.OPENED,
            history
                .accept(open.copy(session = 43))
                .result,
        )
        assertEquals(
            AnnouncementResult.DUPLICATE,
            history
                .accept(close)
                .result,
        )
        assertEquals(
            AnnouncementResult.CLOSED,
            history
                .accept(close.copy(session = 43))
                .result,
        )
    }

    @Test
    fun excessivelyOldSessionsAreEvictedAndCanNoLongerMatchAClosure() {
        val history = AnnouncementHistory(sessionLimit = 2)
        for (session in listOf(42, 43, 44)) {
            history.accept(open.copy(session = session))
        }
        assertEquals(
            AnnouncementResult.UNMATCHED_CLOSE,
            history
                .accept(close)
                .result,
        )
        assertEquals(
            AnnouncementResult.CLOSED,
            history
                .accept(close.copy(session = 43))
                .result,
        )
    }

    @Test
    fun tracksSeparateSourcesAndClosesResourcesEvenWithAQueuedCallback() {
        val fake = FakePlatform()
        val logs = mutableListOf<Pair<String, String>>()
        val observer = ExternalSessionObserver(
            platform = fake,
            log = { event, id, _ -> logs += event to id },
            clock = { 500 },
            elapsed = { 100 },
        )
        observer.start()
        val firstId = observer.state.value.id
        observer.start()
        assertEquals(1, fake.announcementListeners.size)
        assertEquals(
            "initial_query",
            observer.state.value.history
                .single()
                .playbackSource,
        )
        fake.announcementListeners.first()(open)
        fake.playbackListeners.first()(listOf(PlaybackAttributes(usage = 1, contentType = 2, flags = 0)))
        assertEquals(1, observer.state.value.openCount)
        assertEquals(
            "callback",
            observer.state.value.history
                .last()
                .playbackSource,
        )
        observer.stop()
        observer.stop()
        assertEquals(1, fake.receiverReleases)
        assertEquals(1, fake.callbackReleases)
        assertFalse(observer.state.value.running)
        observer.start()
        assertNotEquals(firstId, observer.state.value.id)
        fake.announcementListeners.first()(open)
        fake.playbackListeners.first()(listOf(PlaybackAttributes(usage = 1, contentType = 2, flags = 0)))
        assertEquals(0, observer.state.value.openCount)
        assertEquals(1, observer.state.value.history.size)
        assertEquals(
            listOf("EXTERNAL_OBSERVER_START", "EXTERNAL_OBSERVER_STOP"),
            logs
                .filter {
                    it.second == firstId && (
                        it.first.endsWith("_START") || it.first.endsWith("_STOP")
                    )
                }.map { it.first },
        )
        observer.stop()
    }

    @Test
    fun boundsAndClearsHistory() {
        val fake = FakePlatform()
        val observer = ExternalSessionObserver(
            platform = fake,
            log = { _, _, _ -> },
            elapsed = { 100 },
            historyLimit = 2,
        )
        observer.start()
        for (id in 10..13) {
            fake.announcementListeners.single()(open.copy(session = id))
        }
        assertEquals(4, observer.state.value.openCount)
        assertEquals(
            listOf(12, 13),
            observer.state.value.history
                .map { it.announcement?.sessionId },
        )
        observer.clear()
        assertTrue(
            observer.state.value.history
                .isEmpty(),
        )
        fake.announcementListeners.single()(close.copy(session = 13))
        assertEquals(
            AnnouncementResult.UNMATCHED_CLOSE,
            observer.state.value.history
                .single()
                .announcement
                ?.result,
        )
        observer.stop()
    }

    @Test
    fun handlesPartialRegistrationAndReleasesTheSuccessfulRegistration() {
        val fake = FakePlatform(rejectReceiver = true)
        val observer = ExternalSessionObserver(platform = fake, log = { _, _, _ -> }, elapsed = { 100 })
        observer.start()
        assertEquals(ObservationRegistration.UNAVAILABLE, observer.state.value.receiver)
        assertEquals(ObservationRegistration.REGISTERED, observer.state.value.playback)
        observer.stop()
        assertEquals(0, fake.receiverReleases)
        assertEquals(1, fake.callbackReleases)
    }

    private class FakePlatform(
        private val rejectReceiver: Boolean = false,
    ) : ExternalSessionPlatform {

        val announcementListeners = mutableListOf<(RawAnnouncement) -> Unit>()
        val playbackListeners = mutableListOf<(List<PlaybackAttributes>) -> Unit>()
        var receiverReleases = 0
        var callbackReleases = 0

        override fun registerAnnouncements(
            receive: (RawAnnouncement) -> Unit,
        ): AutoCloseable {
            if (rejectReceiver) throw SecurityException()
            announcementListeners += receive
            return AutoCloseable { receiverReleases++ }
        }

        override fun registerPlayback(
            receive: (List<PlaybackAttributes>) -> Unit,
        ): AutoCloseable {
            playbackListeners += receive
            return AutoCloseable { callbackReleases++ }
        }

        override fun playbackSnapshot(): List<PlaybackAttributes> {
            return emptyList()
        }

        override fun expectedRoute(): String {
            return "expected:speaker"
        }
    }
}

private val open = RawAnnouncement(
    action = AnnouncementAction.OPEN,
    delivery = AnnouncementDelivery.PACKAGE_TARGETED,
    receivedAtMs = 100,
    session = 42,
    reportedPackage = "com.example.player",
    content = 0,
    senderPackage = "com.example.player",
    senderUid = 12000,
)
private val close = open.copy(action = AnnouncementAction.CLOSE)
