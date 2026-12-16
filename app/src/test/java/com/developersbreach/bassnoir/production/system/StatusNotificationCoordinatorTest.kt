package com.developersbreach.bassnoir.production.system

import com.developersbreach.bassnoir.core.datastore.AppPreferenceRead
import com.developersbreach.bassnoir.core.datastore.AppPreferences
import com.developersbreach.bassnoir.core.datastore.AppPreferencesRepository
import com.developersbreach.bassnoir.core.datastore.PreferenceFailure
import com.developersbreach.bassnoir.core.datastore.PreferenceUpdate
import com.developersbreach.bassnoir.feature.notifications.NotificationsDeliveryFailure
import com.developersbreach.bassnoir.production.domain.Attachment
import com.developersbreach.bassnoir.production.domain.Availability
import com.developersbreach.bassnoir.production.domain.NativeControl
import com.developersbreach.bassnoir.production.domain.NativeEnabled
import com.developersbreach.bassnoir.production.domain.PlaybackFailure
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.PlaybackState
import com.developersbreach.bassnoir.production.domain.PlaybackStatus
import com.developersbreach.bassnoir.production.domain.PreferenceInitialization
import com.developersbreach.bassnoir.production.domain.ProcessingEvidence
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StatusNotificationCoordinatorTest {

    @Test
    fun retriesAFinishedPreferenceReadAndWaitsForDepthRestoration() {
        runTest {
            var reads = 0
            val preferences = object : AppPreferencesRepository {

                override val appPreferences = flow {
                    reads++
                    emit(
                        if (reads == 1) {
                            AppPreferenceRead.Failed(failure = PreferenceFailure.Read)
                        } else {
                            AppPreferenceRead.Available(value = AppPreferences(onboardingComplete = true))
                        },
                    )
                }

                override suspend fun update(
                    update: PreferenceUpdate,
                ): PreferenceFailure? {
                    error("Presentation cannot write preferences")
                }
            }
            val playback = MutableStateFlow(PlaybackState(preferenceInitialization = PreferenceInitialization.Loading))
            val sink = Sink()
            val publisher = StatusNotificationCoordinator(
                playback = playback,
                preferences = preferences,
                sink = sink,
                scope = backgroundScope,
            )
            publisher.start()
            runCurrent()
            assertEquals(NotificationsDeliveryFailure.Preferences, publisher.state.value.failure)
            publisher.refresh()
            runCurrent()
            assertEquals(2, reads)
            assertTrue(sink.posts.isEmpty())
            playback.value = PlaybackState(requestedDepth = 65)
            runCurrent()
            assertEquals(65, sink.last?.depth)
            playback.value = playback.value.copy(preferenceInitialization = PreferenceInitialization.Failed)
            runCurrent()
            assertNull(sink.last)
            assertEquals(NotificationsDeliveryFailure.Preferences, publisher.state.value.failure)
        }
    }

    @Test
    fun reportsConfirmedStoreStatusAndNeverInfersActivationFromARequest() {
        runTest {
            val playback = MutableStateFlow(PlaybackState())
            val sink = Sink()
            val publisher = StatusNotificationCoordinator(
                playback = playback,
                preferences = Preferences(),
                sink = sink,
                scope = backgroundScope,
            )
            publisher.start()
            runCurrent()
            assertEquals(PlaybackStatus.Dormant, sink.last?.status)
            val request = PlaybackState(request = PlaybackRequest.Awakened)
            val evidence = ProcessingEvidence(
                generation = 1,
                availability = Availability.Available,
                attachment = Attachment.Attached,
                control = NativeControl.Held,
                enabled = NativeEnabled.Enabled,
            )
            val states = listOf(
                request.copy(processing = evidence.copy(attachment = Attachment.Checking)) to PlaybackStatus.Awakening,
                request.copy(processing = evidence.copy(enabled = NativeEnabled.Unknown)) to PlaybackStatus.Waiting,
                request.copy(processing = evidence) to PlaybackStatus.Awakened,
                request.copy(processing = evidence.copy(control = NativeControl.Lost)) to PlaybackStatus.Interrupted,
                request.copy(processing = evidence.copy(availability = Availability.Unsupported)) to
                    PlaybackStatus.Unavailable,
                request.copy(request = PlaybackRequest.Dormant, processing = evidence) to PlaybackStatus.Releasing,
                PlaybackState(processing = ProcessingEvidence(generation = 2)) to PlaybackStatus.Dormant,
            )
            for ((value, expected) in states) {
                playback.value = value
                runCurrent()
                assertEquals(expected, sink.last?.status)
                assertEquals(value.request == PlaybackRequest.Awakened, sink.last?.canDisable)
            }
        }
    }

    @Test
    fun coalescesDepthButInterruptionAndSavedVisibilityTakeEffectImmediately() {
        runTest {
            val playback = MutableStateFlow(PlaybackState(requestedDepth = 47))
            val preferences = Preferences()
            val sink = Sink()
            val publisher = StatusNotificationCoordinator(
                playback = playback,
                preferences = preferences,
                sink = sink,
                scope = backgroundScope,
            )
            publisher.start()
            runCurrent()
            val count = sink.posts.size
            for (depth in 48..65) {
                playback.value = playback.value.copy(requestedDepth = depth)
                runCurrent()
            }
            assertEquals(count, sink.posts.size)
            advanceTimeBy(StatusNotificationCoordinator.DepthUpdateDelayMillis.milliseconds)
            runCurrent()
            assertEquals(count + 1, sink.posts.size)
            assertEquals(65, sink.last?.depth)
            playback.value = playback.value.copy(requestedDepth = 66)
            runCurrent()
            playback.value =
                playback.value.copy(processing = ProcessingEvidence(failure = PlaybackFailure.ReleaseFailed))
            runCurrent()
            assertEquals(PlaybackStatus.Interrupted, sink.last?.status)
            preferences.read.value = AppPreferenceRead.Available(
                value = AppPreferences(onboardingComplete = true, showDepthInStatus = false),
            )
            runCurrent()
            assertNull(sink.last?.depth)
            advanceTimeBy(200.milliseconds)
            runCurrent()
            assertEquals(PlaybackStatus.Interrupted, sink.last?.status)
            assertNull(sink.last?.depth)
        }
    }

    @Test
    fun permissionAndPreferenceFailuresNeverChangeAudioAndRetryUsesCurrentState() {
        runTest {
            val original = PlaybackState(request = PlaybackRequest.Awakened, requestedDepth = 65)
            val playback = MutableStateFlow(original)
            val preferences = Preferences()
            val sink = Sink()
            val publisher = StatusNotificationCoordinator(
                playback = playback,
                preferences = preferences,
                sink = sink,
                scope = backgroundScope,
            )
            sink.allowed = NotificationAccess.Blocked
            publisher.start()
            runCurrent()
            assertTrue(sink.posts.isEmpty())
            sink.allowed = NotificationAccess.Allowed
            publisher.refresh()
            assertTrue(publisher.state.value.published)
            sink.allowed = NotificationAccess.Blocked
            sink.refresh?.invoke()
            assertFalse(publisher.state.value.permissionEnabled)
            assertNull(sink.last)
            assertEquals(original, playback.value)
            sink.allowed = NotificationAccess.Allowed
            preferences.read.value = AppPreferenceRead.Failed(failure = PreferenceFailure.Read)
            runCurrent()
            assertEquals(NotificationsDeliveryFailure.Preferences, publisher.state.value.failure)
            assertNull(sink.last)
            preferences.read.value = AppPreferenceRead.Available(value = AppPreferences(onboardingComplete = true))
            runCurrent()
            assertTrue(publisher.state.value.published)
            assertEquals(original, playback.value)
        }
    }

    @Test
    fun onboardingAndUnconfirmedPreferencesCannotPublish() {
        runTest {
            val preferences = Preferences()
            preferences.read.value = AppPreferenceRead.Available(value = AppPreferences())
            val sink = Sink()
            val publisher = StatusNotificationCoordinator(
                playback = MutableStateFlow(PlaybackState()),
                preferences = preferences,
                sink = sink,
                scope = backgroundScope,
            )
            publisher.start()
            runCurrent()
            assertTrue(sink.posts.isEmpty())
            preferences.read.value = AppPreferenceRead.Failed(failure = PreferenceFailure.Read)
            runCurrent()
            assertTrue(sink.posts.isEmpty())
            assertFalse(publisher.state.value.published)
        }
    }

    @Test
    fun deliveryFailuresAreTypedAndRecoverWithoutRestartingTheProcess() {
        runTest {
            val sink = Sink()
            sink.cancelSuccess = false
            val publisher = StatusNotificationCoordinator(
                playback = MutableStateFlow(PlaybackState()),
                preferences = Preferences(),
                sink = sink,
                scope = backgroundScope,
            )
            publisher.start()
            runCurrent()
            assertEquals(NotificationsDeliveryFailure.Cancel, publisher.state.value.failure)
            sink.cancelSuccess = true
            sink.observationSuccess = false
            // A new coordinator represents failure to register the platform observer.
            publisher.close()
            val next = StatusNotificationCoordinator(
                playback = MutableStateFlow(PlaybackState()),
                preferences = Preferences(),
                sink = sink,
                scope = backgroundScope,
            )
            next.start()
            runCurrent()
            assertEquals(NotificationsDeliveryFailure.Access, next.state.value.failure)
            sink.observationSuccess = true
            sink.postSuccess = false
            next.refresh()
            assertEquals(NotificationsDeliveryFailure.Publish, next.state.value.failure)
            sink.postSuccess = true
            next.refresh()
            assertTrue(next.state.value.published)
            assertNull(next.state.value.failure)
            sink.allowed = NotificationAccess.Failed
            next.refresh()
            assertEquals(NotificationsDeliveryFailure.Access, next.state.value.failure)
            assertNull(sink.last)
        }
    }

    @Test
    fun dismissalSuppressesCurrentGenerationIncludingHeartbeatButNeverNewRequests() {
        runTest {
            val playback = MutableStateFlow(PlaybackState())
            val sink = Sink()
            val publisher = StatusNotificationCoordinator(
                playback = playback,
                preferences = Preferences(),
                sink = sink,
                scope = backgroundScope,
            )
            publisher.start()
            publisher.start()
            runCurrent()
            assertEquals(1, sink.observations)
            val count = sink.posts.size
            advanceTimeBy(StatusNotificationCoordinator.RenewAfterMillis.milliseconds)
            runCurrent()
            assertEquals(count + 1, sink.posts.size)
            publisher.dismiss(0)
            playback.value = playback.value.copy(requestedDepth = 90)
            runCurrent()
            publisher.refresh()
            advanceTimeBy((StatusNotificationCoordinator.LeaseMillis * 2).milliseconds)
            runCurrent()
            assertEquals(count + 1, sink.posts.size)
            assertTrue(publisher.state.value.dismissed)
            assertEquals(PlaybackRequest.Dormant, playback.value.request)
            playback.value = playback.value.copy(processing = ProcessingEvidence(generation = 1))
            runCurrent()
            assertTrue(publisher.state.value.published)
            publisher.dismiss(0)
            assertTrue(publisher.state.value.published)
            publisher.close()
            val closedCount = sink.posts.size
            advanceTimeBy((StatusNotificationCoordinator.LeaseMillis * 2).milliseconds)
            runCurrent()
            assertEquals(closedCount, sink.posts.size)
            assertNull(sink.last)
        }
    }

    private class Preferences : AppPreferencesRepository {

        val read = MutableStateFlow<AppPreferenceRead>(
            AppPreferenceRead.Available(value = AppPreferences(onboardingComplete = true)),
        )
        override val appPreferences = read

        override suspend fun update(
            update: PreferenceUpdate,
        ): PreferenceFailure? {
            error("Presentation must never write preferences or authorize audio")
        }
    }

    private class Sink : StatusNotificationSink {

        var allowed = NotificationAccess.Allowed
        var observationSuccess = true
        var cancelSuccess = true
        var postSuccess = true
        var observations = 0
        var refresh: (() -> Unit)? = null
        val posts = mutableListOf<StatusNotificationContent>()
        var last: StatusNotificationContent? = null

        override fun observe(
            refresh: () -> Unit,
        ): Boolean {
            observations++
            this.refresh = refresh
            return observationSuccess
        }

        override fun access(): NotificationAccess {
            return allowed
        }

        override fun post(
            content: StatusNotificationContent,
        ): Boolean {
            if (postSuccess) {
                posts += content
                last = content
            }
            return postSuccess
        }

        override fun cancel(): Boolean {
            if (cancelSuccess) last = null
            return cancelSuccess
        }

        override fun close() {
            refresh = null
        }
    }
}
