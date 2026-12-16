package com.developersbreach.bassnoir.production.ui

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.app.Application
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.media.AudioManager
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.developersbreach.bassnoir.BassNoirApplication
import com.developersbreach.bassnoir.MainActivity
import com.developersbreach.bassnoir.R
import com.developersbreach.bassnoir.core.datastore.AppPreferenceRead
import com.developersbreach.bassnoir.core.datastore.AppPreferencesRepository
import com.developersbreach.bassnoir.core.datastore.PreferenceUpdate
import com.developersbreach.bassnoir.core.ui.R as UiResources
import com.developersbreach.bassnoir.feature.notifications.R as NotificationResources
import com.developersbreach.bassnoir.production.domain.Attachment
import com.developersbreach.bassnoir.production.domain.Availability
import com.developersbreach.bassnoir.production.domain.ExpectedRoute
import com.developersbreach.bassnoir.production.domain.NativeControl
import com.developersbreach.bassnoir.production.domain.NativeEnabled
import com.developersbreach.bassnoir.production.domain.PlaybackBackend
import com.developersbreach.bassnoir.production.domain.PlaybackCommand
import com.developersbreach.bassnoir.production.domain.PlaybackIntent
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.PlaybackStatus
import com.developersbreach.bassnoir.production.domain.PlaybackStore
import com.developersbreach.bassnoir.production.domain.ProcessingEvidence
import com.developersbreach.bassnoir.production.system.AndroidStatusNotificationSink
import com.developersbreach.bassnoir.production.system.StatusNotificationContent
import com.developersbreach.bassnoir.production.system.StatusNotificationCoordinator
import com.developersbreach.bassnoir.production.system.StatusNotificationPresentation
import com.developersbreach.bassnoir.production.system.readNotificationAccess
import com.developersbreach.bassnoir.production.ui.di.onboardingTestGraph
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

/** Fixture evidence proves presentation only. The real backend test never authorizes attachment. */
@RunWith(AndroidJUnit4::class)
class StatusNotificationRuntimeTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val manager = context.getSystemService(NotificationManager::class.java)
    private var captureId = AndroidStatusNotificationSink.StatusId
    private val directory = context.filesDir
        .resolve(
            "notification-review/" +
                (InstrumentationRegistry.getArguments().getString("notificationReviewId") ?: "manual"),
        ).apply { mkdirs() }

    @Test
    fun referenceNotificationStates() {
        requireUnlockedDevice()
        check(context.readNotificationAccess().enabled)
        captureId = 2081
        val presentation = StatusNotificationPresentation(context = context)
        presentation.createChannel()
        try {
            for (status in listOf(
                PlaybackStatus.Awakened,
                PlaybackStatus.Waiting,
                PlaybackStatus.Interrupted,
                PlaybackStatus.Unavailable,
                PlaybackStatus.Awakening,
            )) {
                val content = StatusNotificationContent(
                    status = status,
                    depth = if (status == PlaybackStatus.Awakened) 65 else null,
                    generation = 0,
                    canDisable = true,
                )
                manager.notify(captureId, presentation.build(content))
                Thread.sleep(1_500)
                val current = checkNotNull(notification())
                check(current.getLargeIcon() == null)
                check(current.contentView != null && current.bigContentView != null)
                check(current.actions.size == 2)
                val id = when (status) {
                    PlaybackStatus.Awakened -> "notification_active"
                    PlaybackStatus.Waiting -> "notification_waiting"
                    PlaybackStatus.Interrupted -> "notification_interrupted"
                    PlaybackStatus.Unavailable -> "notification_blocked"
                    else -> "notification_starting"
                }
                captureOwnNotification(name = id)
            }
        } finally {
            manager.cancel(captureId)
            captureId = AndroidStatusNotificationSink.StatusId
        }
    }

    @Test
    fun nativeStatusFixturesAndSavedDepthPreference() {
        requireUnlockedDevice()
        check(
            context.readNotificationAccess().enabled,
        ) { "Grant notifications with the host verification script first" }
        val backend = FixtureBackend()
        val graph = onboardingTestGraph(preferences = TestAppPreferences(), backend = backend)
        val store = graph.koin.get<PlaybackStore>()
        val publisher = graph.koin.get<StatusNotificationCoordinator>()
        val driver = NativeOnboardingDriver(directoryName = directory.relativeTo(context.filesDir).path)
        val application = context.applicationContext as Application
        val renderer = ActivityTracker { activity ->
            if (activity is ComponentActivity) {
                publisher.start()
                activity.enableEdgeToEdge()
                activity.setContent { BassNoirApp(graph = graph, motion = false) }
            }
        }
        application.registerActivityLifecycleCallbacks(renderer)
        try {
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                driver.click("Settings")
                driver.click("Notifications")
                driver.await(context.getString(NotificationResources.string.notifications_depth))
                await { store.state.value.preferenceInitialization.name == "Ready" && notification() != null }
                assertPresentation(status = PlaybackStatus.Dormant, canDisable = false)
                captureOwnNotification(name = "fixture_dormant")
                driver.capture("settings_enabled")
                driver.click(context.getString(NotificationResources.string.notifications_depth))
                await {
                    !notification()!!
                        .extras
                        .getCharSequence(
                            Notification.EXTRA_TITLE,
                        ).toString()
                        .contains("Depth")
                }
                driver.click(context.getString(NotificationResources.string.notifications_depth))
                await {
                    notification()!!
                        .extras
                        .getCharSequence(Notification.EXTRA_TITLE)
                        .toString()
                        .contains("Depth")
                }
                main { store.dispatch(PlaybackIntent.SetDepth(depth = 65)) }
                await { title() == "Dormant · Depth 65%" }
                main { store.dispatch(PlaybackIntent.Toggle) }
                val generation = store.state.value.processing.generation
                val active = ProcessingEvidence(
                    generation = generation,
                    availability = Availability.Available,
                    attachment = Attachment.Attached,
                    control = NativeControl.Held,
                    enabled = NativeEnabled.Enabled,
                )
                val fixtures = listOf(
                    active.copy(attachment = Attachment.Checking) to PlaybackStatus.Awakening,
                    active.copy(enabled = NativeEnabled.Unknown) to PlaybackStatus.Waiting,
                    active to PlaybackStatus.Awakened,
                    active.copy(control = NativeControl.Lost) to PlaybackStatus.Interrupted,
                    active.copy(availability = Availability.Unsupported) to PlaybackStatus.Unavailable,
                )
                for ((evidence, status) in fixtures) {
                    main { backend.processing.value = evidence }
                    await {
                        notification()
                            ?.extras
                            ?.getCharSequence(
                                Notification.EXTRA_TITLE,
                            )?.startsWith(label(status = status)) ==
                            true
                    }
                    assertPresentation(status = status, canDisable = true)
                }
                main { store.dispatch(PlaybackIntent.Toggle) }
                await { title().startsWith(label(status = PlaybackStatus.Releasing)) }
                assertPresentation(status = PlaybackStatus.Releasing, canDisable = false)
                main {
                    backend.processing.value = ProcessingEvidence(
                        generation = store.state.value.processing.generation,
                        attachment = Attachment.Detached,
                        enabled = NativeEnabled.Disabled,
                    )
                }
                await { title().startsWith(label(status = PlaybackStatus.Dormant)) }
                driver.await(context.getString(NotificationResources.string.notifications_depth))
                scenario.recreate()
                driver.await(context.getString(NotificationResources.string.notifications_depth))
                check(store.state.value.request == PlaybackRequest.Dormant)
                check(notification() != null)
            }
        } finally {
            application.unregisterActivityLifecycleCallbacks(renderer)
            main { graph.close() }
        }
    }

    @Test
    fun realBackendDisableDismissalDetailsAndRecreation() {
        requireUnlockedDevice()
        check(context.getSystemService(AudioManager::class.java).activePlaybackConfigurations.isEmpty()) {
            "Pause external playback first; real enhancement belongs to AudioRuntimeAcceptanceTest"
        }
        check(context.readNotificationAccess().enabled)
        val application = context.applicationContext as BassNoirApplication
        val preferences = application.dependencies.get<AppPreferencesRepository>()
        val original = runBlocking { preferences.appPreferences.first() as AppPreferenceRead.Available }.value
        val store = application.dependencies.get<PlaybackStore>()
        val publisher = application.dependencies.get<StatusNotificationCoordinator>()
        val driver = NativeOnboardingDriver(directoryName = directory.relativeTo(context.filesDir).path)
        val tracker = ActivityTracker()
        application.registerActivityLifecycleCallbacks(tracker)
        try {
            main {
                val launch = Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                context.startActivity(launch)
            }
            await { tracker.current != null && notification() != null }
            check(store.state.value.request == PlaybackRequest.Dormant)
            val first = notification()!!
            first.deleteIntent.send()
            await { notification() == null }
            main { publisher.refresh() }
            check(notification() == null)
            check(store.state.value.request == PlaybackRequest.Dormant)
            // This test supplies no player lease; it checks request coordination, not enhancement.
            // Real native enhancement is covered by the opt-in AudioRuntimeAcceptanceTest.
            main { store.dispatch(PlaybackIntent.Toggle) }
            await {
                notification()?.actions?.any { it.title == context.getString(R.string.notification_disable) } ==
                    true
            }
            val stale = notification()!!
                .actions
                .single {
                    it.title == context.getString(R.string.notification_disable)
                }.actionIntent
            stale.send()
            await {
                store.state.value.status == PlaybackStatus.Dormant &&
                    title().startsWith(label(status = PlaybackStatus.Dormant))
            }
            check(notification()!!.actions.size == 1)
            main { store.dispatch(PlaybackIntent.Toggle) }
            val generation = store.state.value.processing.generation
            stale.send()
            Thread.sleep(100)
            check(store.state.value.request == PlaybackRequest.Awakened)
            check(store.state.value.processing.generation == generation)
            await { notification()?.actions?.size == 2 }
            notification()!!
                .actions
                .single {
                    it.title == context.getString(
                        R.string.notification_disable,
                    )
                }.actionIntent
                .send()
            await { store.state.value.status == PlaybackStatus.Dormant }
            await { notification()?.actions?.size == 1 }
            notification()!!.contentIntent.send()
            driver.await(context.getString(UiResources.string.service_status))
            driver.capture("details_real_backend")
            val previous = checkNotNull(tracker.current)
            main { previous.recreate() }
            await { tracker.current != null && tracker.current !== previous }
            driver.await(context.getString(UiResources.string.service_status))
            check(store.state.value.request == PlaybackRequest.Dormant)
            await { title().startsWith(label(status = PlaybackStatus.Dormant)) }
            captureOwnNotification(name = "real_dormant")
            notification()!!.deleteIntent.send()
            await { notification() == null }
        } finally {
            main {
                tracker.current?.finish()
                store.dispatch(PlaybackIntent.SetRequest(request = PlaybackRequest.Dormant))
            }
            application.unregisterActivityLifecycleCallbacks(tracker)
            await { store.state.value.status == PlaybackStatus.Dormant }
            // Remembered request is inert; restore its original value without changing other settings.
            runBlocking {
                check(
                    preferences.update(
                        PreferenceUpdate.RememberedRequest(requested = original.rememberedRequest),
                    ) == null,
                )
            }
        }
    }

    @Test
    fun nativeExpiryRemovesAnUnrenewedStatus() {
        val channel = StatusNotificationPresentation(context = context)
        channel.createChannel()
        val expiryId = 1002
        val content = StatusNotificationContent(
            status = PlaybackStatus.Dormant,
            depth = null,
            generation = 0,
            canDisable = false,
        )
        try {
            manager.notify(expiryId, channel.build(content))
            await { manager.activeNotifications.any { it.id == expiryId } }
            await(attempts = 350) { manager.activeNotifications.none { it.id == expiryId } }
        } finally {
            manager.cancel(expiryId)
        }
    }

    private fun assertPresentation(
        status: PlaybackStatus,
        canDisable: Boolean,
    ) {
        val current = checkNotNull(notification())
        check(title().startsWith(label(status = status)))
        check(current.actions.size == if (canDisable) 2 else 1)
        check(current.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0)
        check(current.timeoutAfter == StatusNotificationCoordinator.LeaseMillis)
        check(current.flags and Notification.FLAG_FOREGROUND_SERVICE == 0)
        check(current.channelId == StatusNotificationPresentation.Channel)
        check(current.contentIntent.isImmutable)
        directory.resolve("metadata.txt").appendText("$status: ${title()}; actions=${current.actions.size}\n")
    }

    private fun label(
        status: PlaybackStatus,
    ): String {
        return context.getString(
            when (status) {
                PlaybackStatus.Dormant -> R.string.tile_off
                PlaybackStatus.Awakening -> R.string.tile_starting
                PlaybackStatus.Awakened -> R.string.tile_active
                PlaybackStatus.Waiting -> R.string.tile_waiting
                PlaybackStatus.Unavailable -> R.string.tile_unavailable
                PlaybackStatus.Releasing -> R.string.tile_releasing
                PlaybackStatus.Interrupted -> R.string.tile_interrupted
            },
        )
    }

    private fun notification(): Notification? {
        return manager.activeNotifications.firstOrNull { it.id == captureId }?.notification
    }

    private fun requireUnlockedDevice() {
        check(!context.getSystemService(KeyguardManager::class.java).isKeyguardLocked) {
            "Unlock the Pixel before running native notification UI verification"
        }
    }

    private fun title(): String {
        return notification()
            ?.extras
            ?.getCharSequence(Notification.EXTRA_TITLE)
            ?.toString()
            .orEmpty()
    }

    private fun main(
        action: () -> Unit,
    ) {
        instrumentation.runOnMainSync(action)
    }

    private fun await(
        attempts: Int = 100,
        condition: () -> Boolean,
    ) {
        repeat(attempts) {
            instrumentation.waitForIdleSync()
            if (condition()) return
            Thread.sleep(100)
        }
        error("Native notification did not reach the expected state; title=${title()}")
    }

    /** Capture only our notification card; never retain other apps' notification contents. */
    private fun captureOwnNotification(
        name: String,
    ) {
        val automation = instrumentation.uiAutomation
        automation.serviceInfo = automation.serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
        }
        ParcelFileDescriptor
            .AutoCloseInputStream(
                automation.executeShellCommand("cmd statusbar expand-notifications"),
            ).use { it.readBytes() }

        fun find(
            node: AccessibilityNodeInfo?,
        ): AccessibilityNodeInfo? {
            if (node == null) return null
            if (node.text?.toString() == title() || node.text?.toString() == context.getString(R.string.app_name)) {
                return node
            }
            repeat(node.childCount) { find(node.getChild(it))?.let { found -> return found } }
            return null
        }
        try {
            var found: AccessibilityNodeInfo? = null
            await(attempts = 50) {
                automation.clearCache()
                found = find(automation.rootInActiveWindow)
                found != null
            }
            var node = checkNotNull(found)
            val original = node
            while (node.parent != null &&
                node.viewIdResourceName?.endsWith("/status_bar_latest_event_content") != true
            ) {
                node = node.parent
            }
            if (node.viewIdResourceName?.endsWith("/status_bar_latest_event_content") != true) node = original
            val bounds = Rect()
            node.getBoundsInScreen(bounds)
            val screenshot = checkNotNull(automation.takeScreenshot())
            check(bounds.intersect(0, 0, screenshot.width, screenshot.height))
            val own = Bitmap.createBitmap(screenshot, bounds.left, bounds.top, bounds.width(), bounds.height())
            directory.resolve("$name.png").outputStream().use { own.compress(Bitmap.CompressFormat.PNG, 100, it) }
            own.recycle()
            screenshot.recycle()

            fun expandButton(
                candidate: AccessibilityNodeInfo?,
            ): AccessibilityNodeInfo? {
                if (candidate == null) return null
                if (candidate.viewIdResourceName?.endsWith("/expand_button") == true) return candidate
                repeat(candidate.childCount) { expandButton(candidate.getChild(it))?.let { found -> return found } }
                return null
            }
            val expand = expandButton(node)
            if (expand != null && expand.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                Thread.sleep(600)
                automation.clearCache()
                var expanded = checkNotNull(find(automation.rootInActiveWindow))
                while (expanded.parent != null &&
                    expanded.viewIdResourceName?.endsWith("/status_bar_latest_event_content") != true
                ) {
                    expanded = expanded.parent
                }
                expanded.getBoundsInScreen(bounds)
                val screen = checkNotNull(automation.takeScreenshot())
                check(bounds.intersect(0, 0, screen.width, screen.height))
                val card = Bitmap.createBitmap(screen, bounds.left, bounds.top, bounds.width(), bounds.height())
                directory.resolve("${name}_expanded.png").outputStream().use {
                    card.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
                card.recycle()
                screen.recycle()
            }
        } finally {
            ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand("cmd statusbar collapse")).use {
                it.readBytes()
            }
            Thread.sleep(300)
        }
    }

    private class ActivityTracker(
        private val onCreated: (Activity) -> Unit = {},
    ) : Application.ActivityLifecycleCallbacks {

        @Volatile
        var current: MainActivity? = null

        override fun onActivityPostCreated(
            activity: Activity,
            savedInstanceState: Bundle?,
        ) {
            if (activity is MainActivity) current = activity
            onCreated(activity)
        }

        override fun onActivityCreated(
            activity: Activity,
            savedInstanceState: Bundle?,
        ) { }

        override fun onActivityStarted(
            activity: Activity,
        ) { }

        override fun onActivityResumed(
            activity: Activity,
        ) { }

        override fun onActivityPaused(
            activity: Activity,
        ) { }

        override fun onActivityStopped(
            activity: Activity,
        ) { }

        override fun onActivitySaveInstanceState(
            activity: Activity,
            outState: Bundle,
        ) { }

        override fun onActivityDestroyed(
            activity: Activity,
        ) { }
    }

    private class FixtureBackend : PlaybackBackend {

        override val processing = MutableStateFlow(ProcessingEvidence())
        override val expectedRoute = MutableStateFlow<ExpectedRoute>(ExpectedRoute.Unknown)

        override fun submit(
            command: PlaybackCommand,
        ) { }
    }
}
