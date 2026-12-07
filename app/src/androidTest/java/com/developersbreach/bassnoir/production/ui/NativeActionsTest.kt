package com.developersbreach.bassnoir.production.ui

import android.content.Intent
import androidx.test.platform.app.InstrumentationRegistry
import com.developersbreach.bassnoir.BassNoirApplication
import com.developersbreach.bassnoir.production.domain.*
import com.developersbreach.bassnoir.production.system.NotificationRevokeReceiver
import com.developersbreach.bassnoir.production.system.StatusNotificationPresentation
import org.junit.Assert.*
import org.junit.Test
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.first
import kotlin.time.Duration.Companion.milliseconds

class NativeActionsTest {
    @Test fun staleNotificationActionsCannotRevokeCurrentRequestsAndPresentationNeverPublishes() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val app = context.applicationContext as BassNoirApplication
        instrumentation.runOnMainSync {
            val store = app.dependencies.get<PlaybackStore>()
            store.dispatch(PlaybackIntent.SetRequest(PlaybackRequest.Dormant))
        }
        runBlocking {
            withTimeout(10_000.milliseconds) {
                app.dependencies.get<PlaybackStore>().state.first { it.preferenceInitialization == PreferenceInitialization.Ready }
            }
        }
        instrumentation.runOnMainSync {
            val store = app.dependencies.get<PlaybackStore>()
            store.dispatch(PlaybackIntent.SetRequest(PlaybackRequest.Awakened))
            val generation = store.state.value.processing.generation
            val receiver = NotificationRevokeReceiver()
            fun action(token: String, id: Long) = Intent().setAction(NotificationRevokeReceiver.RevokeAction)
                .putExtra(NotificationRevokeReceiver.ProcessToken, token)
                .putExtra(NotificationRevokeReceiver.Generation, id)
            receiver.onReceive(context, action("previous-process", generation))
            receiver.onReceive(context, action(NotificationRevokeReceiver.processToken, generation - 1))
            assertEquals(PlaybackRequest.Awakened, store.state.value.request)
            val presentation = StatusNotificationPresentation(context)
            presentation.createChannel()
            val notification = presentation.build(store.state.value, showDepth = true)
            assertEquals(2, notification.actions.size)
            receiver.onReceive(context, action(NotificationRevokeReceiver.processToken, generation))
            assertEquals(PlaybackRequest.Dormant, store.state.value.request)
        }
    }
}
