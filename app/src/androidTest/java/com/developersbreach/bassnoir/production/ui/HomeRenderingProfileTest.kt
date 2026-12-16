package com.developersbreach.bassnoir.production.ui

import android.graphics.Color
import android.graphics.Rect
import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import android.view.FrameMetrics
import android.view.Window
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.developersbreach.bassnoir.core.datastore.AppPreferencesRepository
import com.developersbreach.bassnoir.di.createBassNoirGraph
import com.developersbreach.bassnoir.production.backend.PreviewPlaybackBackend
import com.developersbreach.bassnoir.production.domain.ExpectedRoute
import com.developersbreach.bassnoir.production.domain.PlaybackIntent
import com.developersbreach.bassnoir.production.domain.PlaybackStore
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.KoinApplication
import org.koin.dsl.module

/** Opt-in emulator or device sampling using the device viewport and the live slider bounds. */
@RunWith(AndroidJUnit4::class)
class HomeRenderingProfileTest {

    @Test
    fun sampleHomeRendering() {
        val mode = InstrumentationRegistry.getArguments().getString("profileHome")
        assumeTrue(mode == "motion" || mode == "reduced")
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val worker = HandlerThread("home-frame-metrics").apply { start() }
        val samples = HomeFrameSamples()
        var graph: KoinApplication? = null
        try {
            ActivityScenario
                .launch(ComponentActivity::class.java)
                .use { scenario ->
                    lateinit var store: PlaybackStore
                    lateinit var host: ComponentActivity
                    val viewport = Rect()
                    scenario.onActivity { activity ->
                        host = activity
                        activity.enableEdgeToEdge(
                            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                        )
                        val route = ExpectedRoute.Output(
                            kind = ExpectedRoute.Kind.Speaker,
                            name = "JBL Flip 6",
                            bluetooth = true,
                        )
                        store = PlaybackStore(
                            backend = PreviewPlaybackBackend(route = route),
                            scope = activity.lifecycleScope,
                        )
                        viewport.set(activity.windowManager.currentWindowMetrics.bounds)
                        store.dispatch(PlaybackIntent.Toggle)
                        activity.window.addOnFrameMetricsAvailableListener(samples, Handler(worker.looper))
                        val testGraph = createBassNoirGraph(
                            context = activity,
                            overrides = listOf(
                                module {
                                    single { store }
                                    single<AppPreferencesRepository> {
                                        TestAppPreferences()
                                    }
                                },
                            ),
                        )
                        graph = testGraph
                        activity.setContent {
                            val lifecycle by activity.lifecycle.currentStateFlow.collectAsState()
                            BassNoirApp(graph = testGraph, motion = lifecycle.isAtLeast(Lifecycle.State.RESUMED))
                        }
                    }
                    SystemClock.sleep(1600)
                    samples.runWindow("hero_$mode") {
                        SystemClock.sleep(4000)
                    }
                    if (mode == "reduced") {
                        assertEquals("Reduced motion should leave settled Home idle", 0, samples.count())
                    } else {
                        assertTrue("Active Home should animate", samples.count() > 0)
                        val automation = instrumentation.uiAutomation
                        val track = depthBounds(node = automation.rootInActiveWindow)
                        // Some Android builds redact range information in the automation window.
                        val start = track?.let { it.left + 2 } ?: (viewport.width() * .075f).toInt()
                        val end = track?.let { it.right - 2 } ?: (viewport.width() * .925f).toInt()
                        val y = track?.centerY() ?: (viewport.height() * .64f).toInt()
                        samples.runWindow("depth_drag") {
                            for ((from, to) in listOf(start to end, end to start, start to end)) {
                                ParcelFileDescriptor
                                    .AutoCloseInputStream(
                                        automation.executeShellCommand("input swipe $from $y $to $y 650"),
                                    ).use { it.readBytes() }
                            }
                        }
                        val finalDepth = store.state.value.requestedDepth
                        assertTrue(
                            "The profile drag should exercise nearly the full range, got $finalDepth",
                            finalDepth >= 90,
                        )
                        ParcelFileDescriptor
                            .AutoCloseInputStream(
                                automation.executeShellCommand("input keyevent KEYCODE_HOME"),
                            ).use { it.readBytes() }
                        SystemClock.sleep(900)
                        assertTrue(
                            "The app should leave the foreground",
                            !host.lifecycle.currentStateFlow.value
                                .isAtLeast(Lifecycle.State.RESUMED),
                        )
                        samples.runWindow("background") {
                            SystemClock.sleep(1200)
                        }
                        assertEquals("Background should leave settled Home idle", 0, samples.count())
                    }
                    instrumentation.runOnMainSync {
                        host.window.removeOnFrameMetricsAvailableListener(samples)
                    }
                }
        } finally {
            graph?.close()
            worker.quitSafely()
        }
    }

    private fun depthBounds(
        node: AccessibilityNodeInfo?,
    ): Rect? {
        if (node == null) return null
        if (node.contentDescription?.toString() == "Depth" && node.rangeInfo != null) {
            return Rect().also(node::getBoundsInScreen)
        }
        return (0 until node.childCount).firstNotNullOfOrNull {
            depthBounds(node = node.getChild(it))
        }
    }
}

private class HomeFrameSamples : Window.OnFrameMetricsAvailableListener {

    private val draw = LongArray(1000)
    private val total = LongArray(1000)
    private var size = 0
    private var missed = 0
    private var dropped = 0
    private var recording = false

    @Synchronized
    override fun onFrameMetricsAvailable(
        window: Window,
        metrics: FrameMetrics,
        dropCountSinceLastInvocation: Int,
    ) {
        if (!recording || size == total.size || metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) {
            return
        }
        draw[size] = metrics.getMetric(FrameMetrics.DRAW_DURATION)
        total[size] = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
        if (total[size] >= metrics.getMetric(FrameMetrics.DEADLINE)) {
            missed++
        }
        dropped += dropCountSinceLastInvocation
        size++
    }

    fun runWindow(
        label: String,
        exercise: () -> Unit,
    ) {
        val allocatedBefore = bytesAllocated()
        val changesBefore = compositionChanges()
        start()
        exercise()
        stop(
            label = label,
            allocated = bytesAllocated() - allocatedBefore,
            changes = compositionChanges() - changesBefore,
        )
    }

    @Synchronized
    fun count(): Int {
        return size
    }

    @Synchronized
    private fun start() {
        size = 0
        missed = 0
        dropped = 0
        recording = true
    }

    @Synchronized
    private fun stop(
        label: String,
        allocated: Long,
        changes: Long,
    ) {
        recording = false

        fun percentile(
            data: LongArray,
            proportion: Double,
        ): Double {
            if (size == 0) return 0.0
            return data
                .copyOf(size)
                .sortedArray()[
                (size * proportion).toInt().coerceAtMost(size - 1),
            ] / 1e6
        }
        Log.i(
            "BassNoirHomeProfile",
            String.format(
                Locale.ROOT,
                "%s frames=%d deadline_misses=%d dropped=%d draw_ms_p50=%.2f draw_ms_p95=%.2f total_ms_p50=%.2f total_ms_p95=%.2f process_bytes_allocated=%d changes_applied=%d",
                label,
                size,
                missed,
                dropped,
                percentile(draw, .5),
                percentile(draw, .95),
                percentile(total, .5),
                percentile(total, .95),
                allocated,
                changes,
            ),
        )
    }

    private fun compositionChanges(): Long {
        return Recomposer.runningRecomposers.value.sumOf { it.changeCount }
    }

    private fun bytesAllocated(): Long {
        return requireNotNull(Debug.getRuntimeStat("art.gc.bytes-allocated")).toLong()
    }
}
