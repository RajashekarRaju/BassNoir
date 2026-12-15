package com.developersbreach.bassnoir.feature.onboarding

import com.developersbreach.bassnoir.core.datastore.AppPreferenceRead
import com.developersbreach.bassnoir.core.datastore.AppPreferences
import com.developersbreach.bassnoir.core.datastore.AppPreferencesRepository
import com.developersbreach.bassnoir.core.datastore.PreferenceFailure
import com.developersbreach.bassnoir.core.datastore.PreferenceUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingPermissionFlowTest {

    private val fresh = OnboardingNotificationSnapshot(permissionFlowAvailable = true, appEnabled = false)

    @Test
    fun explicitRequestIsDurableBeforeLaunchAndCannotBeDuplicated() {
        checkFlow { repository ->
            val model = permissions(repository = repository)
            observe(model, fresh)
            assertEquals(OnboardingNotificationAccess.NotRequested, model.state.value.notificationAccess)
            model.onEvent(OnboardingEvent.NotificationAction(action = OnboardingNotificationAction.Request))
            model.onEvent(OnboardingEvent.NotificationAction(action = OnboardingNotificationAction.Request))
            assertNull(model.state.value.notificationEffect)
            runCurrent()
            assertTrue(repository.value.notificationRequested)
            assertEquals(1, repository.writes)
            assertEquals(OnboardingEffect.RequestNotifications, model.state.value.notificationEffect)
            model.onEvent(OnboardingEvent.EffectHandled)
            assertNull(model.state.value.notificationEffect)
            assertTrue(model.state.value.notificationBusy)
        }
    }

    @Test
    fun dismissalDoesNotBecomeDenialOrPermanentBlockingAndNeverReplays() {
        checkFlow { repository ->
            val model = permissions(repository = repository)
            observe(model, fresh)
            model.onEvent(OnboardingEvent.NotificationAction(action = OnboardingNotificationAction.Request))
            runCurrent()
            model.onEvent(OnboardingEvent.EffectHandled)
            model.onEvent(OnboardingEvent.NotificationResult(snapshot = fresh))
            runCurrent()
            assertEquals(OnboardingNotificationAccess.Dismissed, model.state.value.notificationAccess)
            assertFalse(repository.value.notificationDenialObserved)
            assertFalse(model.state.value.notificationBusy)
            val recreated = permissions(repository = repository)
            observe(recreated, fresh)
            assertEquals(OnboardingNotificationAccess.Dismissed, recreated.state.value.notificationAccess)
            assertNull(recreated.state.value.notificationEffect)
            recreated.onEvent(OnboardingEvent.NotificationAction(action = OnboardingNotificationAction.Continue))
            assertEquals(OnboardingEffect.Continue, recreated.state.value.notificationEffect)
        }
    }

    @Test
    fun confirmedDenialOffersRetryAndLaterBlockingRequiresHistoryPlusAndroidState() {
        checkFlow { repository ->
            val model = permissions(repository = repository)
            observe(model, fresh.copy(shouldShowRationale = true))
            assertEquals(OnboardingNotificationAccess.Denied, model.state.value.notificationAccess)
            assertTrue(repository.value.notificationDenialObserved)
            model.onEvent(OnboardingEvent.NotificationAction(action = OnboardingNotificationAction.Request))
            runCurrent()
            assertEquals(OnboardingEffect.RequestNotifications, model.state.value.notificationEffect)
            model.onEvent(OnboardingEvent.EffectHandled)
            model.onEvent(OnboardingEvent.NotificationResult(snapshot = fresh))
            runCurrent()
            assertEquals(OnboardingNotificationAccess.SettingsRequired, model.state.value.notificationAccess)
            model.onEvent(OnboardingEvent.NotificationAction(action = OnboardingNotificationAction.Request))
            runCurrent()
            assertNull(model.state.value.notificationEffect)
            model.onEvent(OnboardingEvent.NotificationAction(action = OnboardingNotificationAction.Settings))
            assertEquals(OnboardingEffect.OpenNotificationSettings, model.state.value.notificationEffect)
        }
    }

    @Test
    fun settingsAndBackgroundRefreshReplaceStaleGrantsAndChannelState() {
        checkFlow { repository ->
            val model = permissions(repository = repository)
            observe(model, fresh.copy(granted = true, appEnabled = true))
            assertEquals(OnboardingNotificationAccess.Granted, model.state.value.notificationAccess)
            observe(model, fresh.copy(granted = true, appEnabled = true, channelEnabled = false))
            assertEquals(OnboardingNotificationAccess.SettingsRequired, model.state.value.notificationAccess)
            observe(model, fresh.copy(granted = true, appEnabled = true))
            assertEquals(OnboardingNotificationAccess.Granted, model.state.value.notificationAccess)
            assertEquals(0, repository.writes)
            assertFalse(repository.value.onboardingComplete)
        }
    }

    @Test
    fun legacyAndUnavailableFlowsRejectRuntimeRequestsButAllowContinuation() {
        checkFlow { repository ->
            val model = permissions(repository = repository)
            for (snapshot in listOf(
                fresh.copy(runtimePermissionRequired = false),
                fresh.copy(permissionFlowAvailable = false),
                fresh.copy(revokedByPolicy = true),
            )) {
                observe(model, snapshot)
                model.onEvent(OnboardingEvent.NotificationAction(action = OnboardingNotificationAction.Request))
                runCurrent()
                assertNull(model.state.value.notificationEffect)
                model.onEvent(OnboardingEvent.NotificationAction(action = OnboardingNotificationAction.Continue))
                assertEquals(OnboardingEffect.Continue, model.state.value.notificationEffect)
                model.onEvent(OnboardingEvent.EffectHandled)
            }
            assertEquals(0, repository.writes)
        }
    }

    @Test
    fun storageAndLaunchFailuresNeverTrapOnboardingOrLaunchUnrecordedRequests() {
        checkFlow { repository ->
            val model = permissions(repository = repository)
            observe(model, fresh)
            repository.failure = PreferenceFailure.Write
            model.onEvent(OnboardingEvent.NotificationAction(action = OnboardingNotificationAction.Request))
            runCurrent()
            assertNull(model.state.value.notificationEffect)
            assertNotNull(model.state.value.failure)
            assertFalse(model.state.value.notificationBusy)
            assertEquals(
                OnboardingNotificationAction.Continue,
                model.state.value.notificationAccess
                    .primaryAction(),
            )
            repository.failure = null
            model.onEvent(OnboardingEvent.NotificationAction(action = OnboardingNotificationAction.Request))
            runCurrent()
            assertEquals(OnboardingEffect.RequestNotifications, model.state.value.notificationEffect)
            model.onEvent(OnboardingEvent.EffectHandled)
            model.onEvent(OnboardingEvent.NotificationLaunchFailed)
            assertNotNull(model.state.value.failure)
            assertFalse(model.state.value.notificationBusy)
            model.onEvent(OnboardingEvent.NotificationAction(action = OnboardingNotificationAction.Continue))
            assertEquals(OnboardingEffect.Continue, model.state.value.notificationEffect)
        }
    }

    @Test
    fun failedHistoryReadAllowsSkippingAndRecoversOnlyFromAConfirmedSnapshot() {
        checkFlow { repository ->
            val model = permissions(repository = repository)
            repository.appPreferences.value = AppPreferenceRead.Failed(failure = PreferenceFailure.Read)
            observe(model, fresh)
            assertNotNull(model.state.value.failure)
            model.onEvent(OnboardingEvent.NotificationAction(action = OnboardingNotificationAction.Request))
            runCurrent()
            assertNull(model.state.value.notificationEffect)
            assertFalse(model.state.value.notificationBusy)
            model.onEvent(OnboardingEvent.NotificationAction(action = OnboardingNotificationAction.Continue))
            assertEquals(OnboardingEffect.Continue, model.state.value.notificationEffect)
            model.onEvent(OnboardingEvent.EffectHandled)
            repository.appPreferences.value = AppPreferenceRead.Available(value = repository.value)
            observe(model, fresh)
            assertNull(model.state.value.failure)
            assertEquals(OnboardingNotificationAccess.NotRequested, model.state.value.notificationAccess)
            assertEquals(0, repository.writes)
        }
    }

    private fun permissions(
        repository: Repository,
    ): OnboardingViewModel {
        return OnboardingViewModel(repository = repository, step = OnboardingStep.Permissions)
    }

    private fun TestScope.observe(
        model: OnboardingViewModel,
        snapshot: OnboardingNotificationSnapshot,
    ) {
        model.onEvent(OnboardingEvent.NotificationObserved(snapshot = snapshot))
        runCurrent()
    }

    private fun checkFlow(
        block: suspend TestScope.(Repository) -> Unit,
    ) {
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            try {
                block(Repository())
            } finally {
                Dispatchers.resetMain()
            }
        }
    }

    private class Repository : AppPreferencesRepository {

        var value = AppPreferences()
        override val appPreferences = MutableStateFlow<AppPreferenceRead>(AppPreferenceRead.Available(value = value))
        var failure: PreferenceFailure? = null
        var writes = 0

        override suspend fun update(
            update: PreferenceUpdate,
        ): PreferenceFailure? {
            writes++
            if (failure != null) return failure
            if (update is PreferenceUpdate.NotificationRequestHistory) {
                value = value.copy(notificationRequested = true, notificationDenialObserved = update.denialObserved)
                appPreferences.value = AppPreferenceRead.Available(value = value)
            }
            return null
        }
    }
}
