package com.developersbreach.bassnoir.feature.notifications

import com.developersbreach.bassnoir.core.datastore.AppPreferenceRead
import com.developersbreach.bassnoir.core.datastore.AppPreferences
import com.developersbreach.bassnoir.core.datastore.AppPreferencesRepository
import com.developersbreach.bassnoir.core.datastore.PreferenceFailure
import com.developersbreach.bassnoir.core.datastore.PreferenceUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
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
class NotificationsViewModelTest {

    @Test
    fun deliveryStateUpdatesSettingsAndRetryRefreshesOnlyPresentation() {
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            try {
                val delivery = Delivery()
                val model = NotificationsViewModel(repository = Repository(), delivery = delivery)
                runCurrent()
                delivery.state.value = NotificationsDeliveryState(
                    permissionEnabled = true,
                    failure = NotificationsDeliveryFailure.Publish,
                )
                runCurrent()
                assertTrue(model.state.value.permissionEnabled)
                assertNotNull(model.state.value.failure)
                assertTrue(model.state.value.canRetry)
                model.onEvent(NotificationsEvent.Retry)
                runCurrent()
                assertEquals(1, delivery.refreshes)
                delivery.state.value = NotificationsDeliveryState(permissionEnabled = true, published = true)
                runCurrent()
                assertNull(model.state.value.failure)
                delivery.state.value = NotificationsDeliveryState(dismissed = true)
                runCurrent()
                assertFalse(model.state.value.permissionEnabled)
                assertTrue(model.state.value.delivery.dismissed)
            } finally {
                Dispatchers.resetMain()
            }
        }
    }

    @Test
    fun writeFailureRetainsSavedValuesAndRetryReloadsWithoutFabricatingSuccess() {
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            try {
                val repository = Repository()
                val model = NotificationsViewModel(repository = repository, delivery = Delivery())
                runCurrent()
                assertFalse(model.state.value.loading)
                repository.failure = PreferenceFailure.Write
                model.onEvent(NotificationsEvent.Update(value = PreferenceUpdate.ShowDepthInStatus(enabled = false)))
                runCurrent()
                assertNotNull(model.state.value.failure)
                assertTrue(model.state.value.preferences.showDepthInStatus)
                model.onEvent(NotificationsEvent.Retry)
                runCurrent()
                assertNull(model.state.value.failure)
                repository.failure = null
                model.onEvent(NotificationsEvent.Update(value = PreferenceUpdate.ShowDepthInStatus(enabled = false)))
                runCurrent()
                assertFalse(model.state.value.preferences.showDepthInStatus)
                repository.read.value = AppPreferenceRead.Failed(failure = PreferenceFailure.Corruption)
                runCurrent()
                assertFalse(model.state.value.canRetry)
                model.onEvent(NotificationsEvent.Update(value = PreferenceUpdate.ShowDepthInStatus(enabled = true)))
                runCurrent()
                assertFalse(model.state.value.preferences.showDepthInStatus)
                assertNotNull(model.state.value.failure)
            } finally {
                Dispatchers.resetMain()
            }
        }
    }

    private class Delivery : NotificationsDelivery {

        override val state = MutableStateFlow(NotificationsDeliveryState())
        var refreshes = 0

        override fun refresh() {
            refreshes++
        }
    }

    private class Repository : AppPreferencesRepository {

        val read = MutableStateFlow<AppPreferenceRead>(AppPreferenceRead.Available(value = AppPreferences()))
        override val appPreferences = read
        var failure: PreferenceFailure? = null

        override suspend fun update(
            update: PreferenceUpdate,
        ): PreferenceFailure? {
            if (failure == null && update is PreferenceUpdate.ShowDepthInStatus) {
                read.value = AppPreferenceRead.Available(value = AppPreferences(showDepthInStatus = update.enabled))
            }
            return failure
        }
    }
}
