package com.developersbreach.bassnoir.production.ui

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.PowerManager
import android.view.KeyEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.platform.app.InstrumentationRegistry
import com.developersbreach.bassnoir.BassNoirApplication
import com.developersbreach.bassnoir.MainActivity
import com.developersbreach.bassnoir.R
import com.developersbreach.bassnoir.core.datastore.AppPreferenceRead
import com.developersbreach.bassnoir.core.datastore.AppPreferencesRepository
import com.developersbreach.bassnoir.core.datastore.PreferenceUpdate
import com.developersbreach.bassnoir.production.audio.SessionPlaybackBackend
import com.developersbreach.bassnoir.production.domain.PlaybackBackend
import com.developersbreach.bassnoir.production.domain.PlaybackIntent
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.PlaybackStatus
import com.developersbreach.bassnoir.production.domain.PlaybackStore
import com.developersbreach.bassnoir.production.domain.PreferenceInitialization
import java.io.FileInputStream
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Opt-in real playback only. No fake backend, adopted identity, session extras or host authority. */
class AudioRuntimeAcceptanceTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val graph get() = (context.applicationContext as BassNoirApplication).dependencies
    private val store get() = graph.get<PlaybackStore>()
    private val manager = context.getSystemService(NotificationManager::class.java)

    @Test
    fun realScreenOffMonitoringAndNativeStop() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("screenOffAcceptance") == "true")
        check(!context.filesDir.resolve("audio-session-uncertain").exists())
        val preferences = graph.get<AppPreferencesRepository>()
        val original = runBlocking { preferences.appPreferences.first() as AppPreferenceRead.Available }.value
        val driver = NativeOnboardingDriver(directoryName = "baseline-acceptance")
        val activity = instrumentation.startActivitySync(
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        try {
            driver.await("Dormant")
            transport(command = "pause")
            Thread.sleep(1_000)
            transport(command = "play")
            Thread.sleep(1_000)
            driver.click("Dormant")
            await { store.state.value.status == PlaybackStatus.Awakened }
            val stop = checkNotNull(manager.activeNotifications.singleOrNull { it.id == 72 })
                .notification
                .actions
                .single { it.title == "Turn off" }
                .actionIntent
            shell(command = "input keyevent KEYCODE_SLEEP")
            await { !context.getSystemService(PowerManager::class.java).isInteractive }
            repeat(120) {
                Thread.sleep(1_000)
                check(!context.getSystemService(PowerManager::class.java).isInteractive)
                check(store.state.value.status == PlaybackStatus.Awakened)
                check(store.state.value.processing.actualDepth == store.state.value.requestedDepth)
            }
            stop.send()
            await { store.state.value.status == PlaybackStatus.Dormant }
            check(!context.filesDir.resolve("audio-session-uncertain").exists())
            context.filesDir.resolve("baseline-acceptance/screen-off.txt").writeText(
                "120 screen-off samples: Awakened, native Depth confirmed; real execution stop -> Dormant; no journal\n",
            )
        } finally {
            instrumentation.runOnMainSync {
                store.dispatch(PlaybackIntent.SetRequest(request = PlaybackRequest.Dormant))
                activity.finish()
            }
            shell(command = "input keyevent KEYCODE_WAKEUP")
            runBlocking {
                check(
                    preferences.update(PreferenceUpdate.RememberedRequest(requested = original.rememberedRequest)) ==
                        null,
                )
            }
        }
    }

    @Test
    fun realHomeDepthServiceStatusAndBothNativeStopActionsShareOneStore() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("realAudioAcceptance") == "true")
        check(graph.get<PlaybackBackend>() is SessionPlaybackBackend)
        check(context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
        check(context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
        check(!context.filesDir.resolve("audio-session-uncertain").exists()) {
            "End the previous player session and verify recovery before real-audio acceptance"
        }
        val preferences = graph.get<AppPreferencesRepository>()
        val original = runBlocking { preferences.appPreferences.first() as AppPreferenceRead.Available }.value
        val driver = NativeOnboardingDriver(directoryName = "baseline-acceptance")
        await { store.state.value.preferenceInitialization == PreferenceInitialization.Ready }
        val originalDepth = store.state.value.requestedDepth
        try {
            val activity = instrumentation.startActivitySync(
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            try {
                driver.await("Dormant")
                // Real player transport causes its own OPEN; no session is fabricated by the test.
                transport(command = "pause")
                Thread.sleep(1_000)
                transport(command = "play")
                Thread.sleep(1_000)
                driver.click("Dormant")
                await { store.state.value.status == PlaybackStatus.Awakened }
                driver.capture("home_awakened", waitForIdle = false)

                setDepth(value = if (originalDepth == 45) 40 else 45)
                val changed = if (originalDepth == 45) 40 else 45
                await { store.state.value.processing.actualDepth == changed }
                driver.capture("home_depth_changed", waitForIdle = false)
                setDepth(value = originalDepth)
                await { store.state.value.processing.actualDepth == originalDepth }

                await {
                    statusNotification()?.extras?.getCharSequence(Notification.EXTRA_TITLE)?.startsWith("Awakened") ==
                        true
                }
                check(store.state.value.processing.actualDepth == originalDepth)
                checkNotNull(statusNotification()).contentIntent.send()
                driver.await("Service status")
                driver.await("Attached")
                driver.await("Held")
                driver.await("Enabled")
                driver.capture("service_status_active")
                driver.click("Disable request")
                await { store.state.value.status == PlaybackStatus.Dormant }
                check(!context.filesDir.resolve("audio-session-uncertain").exists())
                instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
                driver.await("Dormant")

                driver.click("Dormant")
                await { store.state.value.status == PlaybackStatus.Awakened }
                await { statusNotification()?.actions?.size == 2 }
                val stale = checkNotNull(statusNotification())
                    .actions
                    .single { it.title == context.getString(R.string.notification_disable) }
                    .actionIntent
                stale.send()
                await { store.state.value.status == PlaybackStatus.Dormant }
                driver.capture("optional_notification_stopped")

                driver.click("Dormant")
                await { store.state.value.status == PlaybackStatus.Awakened }
                val generation = store.state.value.processing.generation
                stale.send()
                Thread.sleep(300)
                check(store.state.value.request == PlaybackRequest.Awakened)
                check(store.state.value.processing.generation == generation)
                val execution = checkNotNull(manager.activeNotifications.singleOrNull { it.id == 72 }).notification
                execution.actions
                    .single { it.title == "Turn off" }
                    .actionIntent
                    .send()
                await { store.state.value.status == PlaybackStatus.Dormant }
                driver.capture("execution_notification_stopped")
                check(!context.filesDir.resolve("audio-session-uncertain").exists())
            } finally {
                // Native notification entry points may reorder the task. Finish the real entry
                // Activity without ActivityScenario's Android-preview DESTROYED wait.
                instrumentation.runOnMainSync { activity.finish() }
            }
        } finally {
            instrumentation.runOnMainSync {
                store.dispatch(PlaybackIntent.SetRequest(request = PlaybackRequest.Dormant))
                store.dispatch(PlaybackIntent.SetDepth(depth = originalDepth))
                store.dispatch(PlaybackIntent.FinishDepth)
            }
            await { store.state.value.status == PlaybackStatus.Dormant }
            runBlocking {
                check(
                    preferences.update(PreferenceUpdate.RememberedRequest(requested = original.rememberedRequest)) ==
                        null,
                )
            }
        }
    }

    private fun statusNotification(): Notification? {
        return manager.activeNotifications.singleOrNull { it.id == 1001 }?.notification
    }

    private fun transport(
        command: String,
    ) {
        shell(command = "cmd media_session dispatch $command")
    }

    private fun shell(
        command: String,
    ) {
        instrumentation.uiAutomation.executeShellCommand(command).use {
            FileInputStream(it.fileDescriptor).use { input -> input.readBytes() }
        }
    }

    private fun setDepth(
        value: Int,
    ) {
        fun slider(
            node: AccessibilityNodeInfo?,
        ): AccessibilityNodeInfo? {
            if (node == null) return null
            if (node.className == "android.widget.SeekBar" && node.contentDescription == "Depth") return node
            repeat(node.childCount) { index -> slider(node.getChild(index))?.let { return it } }
            return null
        }
        val node = checkNotNull(slider(instrumentation.uiAutomation.rootInActiveWindow))
        check(
            node.performAction(
                AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.id,
                Bundle().apply { putFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, value.toFloat()) },
            ),
        )
    }

    private fun await(
        condition: () -> Boolean,
    ) {
        runBlocking {
            withTimeout(25.seconds) {
                while (!condition()) delay(100)
            }
        }
    }
}
