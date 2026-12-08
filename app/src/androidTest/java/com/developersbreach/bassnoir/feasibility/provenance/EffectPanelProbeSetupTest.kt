package com.developersbreach.bassnoir.feasibility.provenance

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.media.audiofx.AudioEffect
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EffectPanelProbeSetupTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val manager = context.packageManager
    private val panel = ComponentName(context, EffectPanelProbeActivity::class.java)
    private val receiver = ComponentName(context, PanelProbeReceiver::class.java)

    @Test
    fun probeComponentsAreDisabledByDefault() {
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, manager.getComponentEnabledSetting(panel))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, manager.getComponentEnabledSetting(receiver))
        assertNull(manager.resolveActivity(panelIntent(), PackageManager.MATCH_DEFAULT_ONLY))
        assertEquals(0, manager.queryBroadcastReceivers(openIntent(), 0).size)
    }

    @Test
    fun enableComponentsForIsolatedMatrix() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("provenanceMatrix") == "enable")
        setComponents(state = PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
        assertNotNull(manager.resolveActivity(panelIntent(), PackageManager.MATCH_DEFAULT_ONLY))
        assertEquals(
            1,
            manager.queryBroadcastReceivers(openIntent(), 0).size,
        )
    }

    @Test
    fun restoreComponentDefaults() {
        setComponents(state = PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
        probeComponentsAreDisabledByDefault()
    }

    private fun setComponents(
        state: Int,
    ) {
        for (component in listOf(panel, receiver)) {
            manager.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
        }
    }

    private fun panelIntent(): Intent {
        return Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).setPackage(context.packageName)
    }

    private fun openIntent(): Intent {
        return Intent(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION).setPackage(context.packageName)
    }
}
