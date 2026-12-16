package com.developersbreach.bassnoir.production.ui

import android.content.Intent
import androidx.test.platform.app.InstrumentationRegistry
import com.developersbreach.bassnoir.BassNoirApplication
import com.developersbreach.bassnoir.core.datastore.AppPreferenceRead
import com.developersbreach.bassnoir.core.datastore.AppPreferencesRepository
import com.developersbreach.bassnoir.core.datastore.PreferenceUpdate
import com.developersbreach.bassnoir.production.domain.PlaybackIntent
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.PlaybackStatus
import com.developersbreach.bassnoir.production.domain.PlaybackStore
import com.developersbreach.bassnoir.production.domain.PreferenceInitialization
import com.developersbreach.bassnoir.production.system.NotificationRevokeReceiver
import com.developersbreach.bassnoir.production.system.StatusNotificationPresentation
import com.developersbreach.bassnoir.production.system.toStatusNotificationContent
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

class NativeActionsTest {

    @Test
    fun staleNotificationActionsCannotRevokeCurrentRequestsAndPresentationNeverPublishes() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val app = context.applicationContext as BassNoirApplication
        val preferences = app.dependencies.get<AppPreferencesRepository>()
        val original = runBlocking { preferences.appPreferences.first() as AppPreferenceRead.Available }.value
        try {
            instrumentation.runOnMainSync {
                val store = app.dependencies.get<PlaybackStore>()
                store.dispatch(PlaybackIntent.SetRequest(request = PlaybackRequest.Dormant))
            }
            runBlocking {
                withTimeout(10_000.milliseconds) {
                    app.dependencies.get<PlaybackStore>().state.first {
                        it.preferenceInitialization == PreferenceInitialization.Ready
                    }
                }
            }
            instrumentation.runOnMainSync {
                val store = app.dependencies.get<PlaybackStore>()
                store.dispatch(PlaybackIntent.SetRequest(request = PlaybackRequest.Awakened))
                val generation = store.state.value.processing.generation
                val receiver = NotificationRevokeReceiver()

                fun action(
                    token: String,
                    id: Long,
                ): Intent {
                    return Intent()
                        .setAction(NotificationRevokeReceiver.RevokeAction)
                        .putExtra(
                            NotificationRevokeReceiver.ProcessToken,
                            token,
                        ).putExtra(NotificationRevokeReceiver.Generation, id)
                }
                receiver.onReceive(context, action("previous-process", generation))
                receiver.onReceive(context, action(NotificationRevokeReceiver.processToken, generation - 1))
                assertEquals(PlaybackRequest.Awakened, store.state.value.request)
                val presentation = StatusNotificationPresentation(context = context)
                presentation.createChannel()
                val notification = presentation.build(store.state.value.toStatusNotificationContent(showDepth = true))
                assertEquals(2, notification.actions.size)
                receiver.onReceive(context, action(NotificationRevokeReceiver.processToken, generation))
                assertEquals(PlaybackRequest.Dormant, store.state.value.request)
            }
        } finally {
            instrumentation.runOnMainSync {
                app.dependencies.get<PlaybackStore>().dispatch(
                    PlaybackIntent.SetRequest(request = PlaybackRequest.Dormant),
                )
            }
            runBlocking {
                withTimeout(10_000.milliseconds) {
                    app.dependencies
                        .get<PlaybackStore>()
                        .state
                        .first { it.status == PlaybackStatus.Dormant }
                }
                check(
                    preferences.update(PreferenceUpdate.RememberedRequest(requested = original.rememberedRequest)) ==
                        null,
                )
            }
        }
    }
}
