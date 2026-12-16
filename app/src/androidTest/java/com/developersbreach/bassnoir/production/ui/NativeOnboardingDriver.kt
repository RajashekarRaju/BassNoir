package com.developersbreach.bassnoir.production.ui

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.platform.app.InstrumentationRegistry

/** Native accessibility driver, independent of Espresso initialization on preview Android versions. */
internal class NativeOnboardingDriver(
    directoryName: String,
) {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    fun find(
        root: AccessibilityNodeInfo?,
        label: String,
    ): AccessibilityNodeInfo? {
        if (root == null) return null
        if (root.text?.toString() == label || root.contentDescription?.toString() == label) return root
        repeat(root.childCount) { index -> find(root.getChild(index), label)?.let { return it } }
        return null
    }

    fun await(
        label: String,
    ): AccessibilityNodeInfo {
        repeat(50) {
            instrumentation.waitForIdleSync()
            if (Build.VERSION.SDK_INT >= 33) instrumentation.uiAutomation.clearCache()
            find(instrumentation.uiAutomation.rootInActiveWindow, label)?.let { return it }

            fun scrollable(
                root: AccessibilityNodeInfo?,
            ): AccessibilityNodeInfo? {
                if (root == null) return null
                if (root.isScrollable) return root
                repeat(root.childCount) { index -> scrollable(root.getChild(index))?.let { return it } }
                return null
            }
            scrollable(instrumentation.uiAutomation.rootInActiveWindow)?.performAction(
                if (label != "Back" && !label.startsWith("0")) {
                    AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                } else {
                    AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                },
            )
            if (it % 5 == 0 && instrumentation.uiAutomation.rootInActiveWindow?.packageName ==
                instrumentation.targetContext.packageName
            ) {
                val bounds = Rect()
                instrumentation.uiAutomation.rootInActiveWindow?.getBoundsInScreen(bounds)
                val forward = label != "Back" && !label.startsWith("0")
                val startY = bounds.top + bounds.height() * if (forward) .8f else .25f
                val endY = bounds.top + bounds.height() * if (forward) .25f else .8f
                val start = SystemClock.uptimeMillis()
                for (frame in 0..12) {
                    val action = when (frame) {
                        0 -> MotionEvent.ACTION_DOWN
                        12 -> MotionEvent.ACTION_UP
                        else -> MotionEvent.ACTION_MOVE
                    }
                    val event = MotionEvent.obtain(
                        start,
                        SystemClock.uptimeMillis(),
                        action,
                        bounds.exactCenterX(),
                        startY + (endY - startY) * frame / 12f,
                        0,
                    )
                    event.source = InputDevice.SOURCE_TOUCHSCREEN
                    instrumentation.uiAutomation.injectInputEvent(event, true)
                    event.recycle()
                    Thread.sleep(25)
                }
            }
            Thread.sleep(100)
        }
        capture(id = "failure")
        val labels = StringBuilder()

        fun dump(
            node: AccessibilityNodeInfo?,
        ) {
            if (node == null) return
            labels.appendLine("${node.packageName}: ${node.text} / ${node.contentDescription}")
            repeat(node.childCount) { index -> dump(node.getChild(index)) }
        }
        dump(instrumentation.uiAutomation.rootInActiveWindow)
        directory.resolve("accessibility.txt").writeText(labels.toString())
        error("Missing accessible onboarding control: $label")
    }

    fun click(
        label: String,
    ) {
        var node = await(label = label)
        while (!node.isClickable) node = checkNotNull(node.parent)
        check(node.performAction(AccessibilityNodeInfo.ACTION_CLICK))
        Thread.sleep(500)
    }

    private val directory = instrumentation.targetContext.filesDir
        .resolve(directoryName)
        .apply { mkdirs() }

    fun capture(
        id: String,
        waitForIdle: Boolean = true,
    ) {
        // A continuously animated real Home need not become idle to produce a valid screenshot.
        if (waitForIdle) instrumentation.waitForIdleSync()
        Thread.sleep(300)
        val image = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        directory.resolve("$id.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        image.recycle()
    }
}
