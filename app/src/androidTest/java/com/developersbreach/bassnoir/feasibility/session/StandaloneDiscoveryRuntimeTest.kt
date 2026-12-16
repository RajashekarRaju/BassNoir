package com.developersbreach.bassnoir.feasibility.session

import android.content.ComponentName
import android.content.pm.PackageManager
import android.media.AudioManager
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.developersbreach.bassnoir.feasibility.provenance.EffectPanelProbeActivity
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Opt-in observation of a real external player; never constructs effects or adopts shell identity. */
@RunWith(AndroidJUnit4::class)
class StandaloneDiscoveryRuntimeTest {

    @Test
    fun observeRealPlayerDiscoveryWithoutHostAuthorization() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        assumeTrue(InstrumentationRegistry.getArguments().getString("standaloneDiscovery") == "true")
        val context = instrumentation.targetContext
        val platform = AndroidExternalSessionPlatform(context = context)
        val panel = ComponentName(context, EffectPanelProbeActivity::class.java)
        val previous = context.packageManager.getComponentEnabledSetting(panel)
        val events = CopyOnWriteArrayList<RawAnnouncement>()
        var receiver: AutoCloseable? = null
        try {
            context.packageManager.setComponentEnabledSetting(
                panel,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            instrumentation.runOnMainSync {
                receiver = platform.registerAnnouncements { event ->
                    events.add(event)
                    Log.i("BassNoirDiscovery", "announcement=$event")
                }
            }
            Log.i("BassNoirDiscovery", "READY no_shell_identity=true no_effect_construction=true")
            val seconds = InstrumentationRegistry
                .getArguments()
                .getString("observationSeconds")
                ?.toIntOrNull()
                ?.coerceIn(10, 300) ?: 90
            var lastSnapshot = ""
            repeat(seconds) {
                Thread.sleep(1_000)
                val configs = context.getSystemService(AudioManager::class.java).activePlaybackConfigurations
                val snapshot = configs.toString()
                if (snapshot != lastSnapshot) {
                    lastSnapshot = snapshot
                    Log.i("BassNoirDiscovery", "public_playback=$snapshot")
                }
            }
            Log.i("BassNoirDiscovery", "COMPLETE announcements=${events.size}")
        } finally {
            instrumentation.runOnMainSync { receiver?.close() }
            context.packageManager.setComponentEnabledSetting(panel, previous, PackageManager.DONT_KILL_APP)
        }
    }
}
