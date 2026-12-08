package com.developersbreach.bassnoir.feasibility.session

import android.content.Intent
import android.media.audiofx.AudioEffect
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExternalSessionPlatformTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test
    fun publicRegistrationAndPackageTargetedDeliveryCanBeReleased() {
        val platform = AndroidExternalSessionPlatform(context = context)
        val announcements = LinkedBlockingQueue<RawAnnouncement>()
        lateinit var receiver: AutoCloseable
        lateinit var playback: AutoCloseable
        instrumentation.runOnMainSync {
            receiver = platform.registerAnnouncements {
                announcements.add(it)
            }
            playback = platform.registerPlayback {}
            assertNotNull(platform.playbackSnapshot())
        }
        try {
            context.sendBroadcast(
                Intent(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
                    .setPackage(context.packageName)
                    .putExtra(
                        AudioEffect.EXTRA_PACKAGE_NAME,
                        context.packageName,
                    ).putExtra(AudioEffect.EXTRA_AUDIO_SESSION, 353),
            )
            val event = announcements.poll(5, TimeUnit.SECONDS)!!
            assertEquals(AnnouncementAction.OPEN, event.action)
            assertEquals(AnnouncementDelivery.PACKAGE_TARGETED, event.delivery)
            assertEquals(353, event.session)
        } finally {
            instrumentation.runOnMainSync {
                playback.close()
                receiver.close()
            }
        }
    }

    @Test
    fun separateFixtureDeliversItsRealSessionWithOpenAndClose() {
        val platform = AndroidExternalSessionPlatform(context = context)
        val announcements = LinkedBlockingQueue<RawAnnouncement>()
        lateinit var receiver: AutoCloseable
        instrumentation.runOnMainSync {
            receiver = platform.registerAnnouncements {
                announcements.add(it)
            }
        }
        try {
            // Test-only launch. The separate APK plays the tone and sends the broadcasts.
            val command = instrumentation.uiAutomation.executeShellCommand(
                "am start -W -n $FIXTURE_PACKAGE/.FixtureActivity --es scenario B",
            )
            ParcelFileDescriptor
                .AutoCloseInputStream(command)
                .bufferedReader()
                .use { input ->
                    assertTrue(input.readText().contains("Status: ok"))
                }
            val history = AnnouncementHistory()
            val open = history.accept(announcements.poll(15, TimeUnit.SECONDS)!!)
            // Ordinary OPEN delivery from a matching fixture build grants no attachment consent.
            assertNull(
                runBlocking {
                    FixtureConsentClient(context = context).confirm(open)
                },
            )
            val close = history.accept(announcements.poll(12, TimeUnit.SECONDS)!!)
            assertEquals(FIXTURE_PACKAGE, open.reportedPackage)
            assertEquals(AnnouncementResult.OPENED, open.result)
            assertTrue((open.sessionId ?: 0) > 0)
            assertEquals(AnnouncementResult.CLOSED, close.result)
            assertEquals(open.sessionId, close.sessionId)
        } finally {
            instrumentation.runOnMainSync { receiver.close() }
        }
    }

    private companion object {
        const val FIXTURE_PACKAGE = "com.developersbreach.bassnoir.sessionfixture"
    }
}
