package com.developersbreach.bassnoir.feasibility.provenance

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.audiofx.AudioEffect
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.developersbreach.bassnoir.feasibility.session.AnnouncementAction
import com.developersbreach.bassnoir.feasibility.session.AnnouncementHistory
import com.developersbreach.bassnoir.ui.theme.BassNoirTheme
import java.util.UUID

internal const val PROVENANCE_TAG = "BassNoirProvenance"
internal const val TRACE = "com.developersbreach.bassnoir.provenance.TRACE"
internal const val SEQUENCE = "com.developersbreach.bassnoir.provenance.SEQUENCE"
internal const val SENT_AT = "com.developersbreach.bassnoir.provenance.SENT_AT"
private const val INSTANCE = "probe_instance"

class EffectPanelProbeActivity : ComponentActivity() {

    private lateinit var instance: String
    private var trace: String? = null
    private val history = AnnouncementHistory()
    private var listening = false
    private val receiver = object : BroadcastReceiver() {

        override fun onReceive(
            context: Context,
            intent: Intent,
        ) {
            recordProbeBroadcast(intent, "runtime", history)
        }
    }

    @Suppress("DEPRECATION")
    override fun onCreate(
        savedInstanceState: Bundle?,
    ) {
        super.onCreate(savedInstanceState)
        instance = savedInstanceState?.getString(INSTANCE) ?: UUID.randomUUID().toString()
        trace = intent.probeTrace()
        val extras = runCatching {
            val bundle = intent.extras
            Triple(
                bundle?.get(AudioEffect.EXTRA_AUDIO_SESSION),
                bundle?.get(AudioEffect.EXTRA_PACKAGE_NAME),
                bundle?.get(AudioEffect.EXTRA_CONTENT_TYPE),
            )
        }
        val reported = extras.getOrNull()
        val session = reported?.first as? Int
        val senderClaim = (reported?.second as? String).safePackage()
        val calling = callingPackage.safePackage()
        val launched = if (Build.VERSION.SDK_INT >= 34) launchedFromPackage.safePackage() else "-"
        val launchedUid = if (Build.VERSION.SDK_INT >= 34) launchedFromUid else -1
        val componentCaller = if (Build.VERSION.SDK_INT >= 35) initialCaller else null
        val callerIdentity = if (Build.VERSION.SDK_INT >= 35) componentCaller?.getPackage().safePackage() else "-"
        val callerUid = if (Build.VERSION.SDK_INT >= 35) componentCaller?.uid ?: -1 else -1
        val displayAction = intent.action == AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL
        record(
            event = "create",
            fields = "recreated=${savedInstanceState != null} display_action=$displayAction " +
                "calling_package=$calling calling_activity=${callingActivity?.className ?: "-"} " +
                "launch_package=$launched launch_uid=$launchedUid " +
                "component_caller=$callerIdentity component_uid=$callerUid " +
                "claimed_package=$senderClaim session=${session ?: "-"} session_type=${reported?.first.probeType()} " +
                "content=${reported?.third as? Int ?: "-"} extras_readable=${extras.isSuccess} " +
                "intent_package=${intent.`package`.safePackage()}",
        )
        setContent {
            BassNoirTheme(darkTheme = true, dynamicColor = false) {
                Column(
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Effect panel provenance")
                    Text("Caller $calling")
                    Text("Launcher $launched · UID $launchedUid")
                    Text("Reported session ${session ?: "unavailable"}")
                    Text("Observation only")
                    Button(onClick = ::returnObservation) {
                        Text("Return result")
                    }
                    Button(onClick = ::finish) {
                        Text("Cancel")
                    }
                    Button(onClick = ::recreate) {
                        Text("Recreate panel")
                    }
                }
            }
        }
    }

    private fun returnObservation() {
        record(event = "return_result")
        setResult(RESULT_OK, Intent().putExtra(TRACE, trace))
        finish()
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply {
            AnnouncementAction.entries.forEach {
                addAction(it.intentAction)
            }
        }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        listening = true
        record(event = "start")
    }

    override fun onResume() {
        super.onResume()
        record(event = "resume")
    }

    override fun onSaveInstanceState(
        outState: Bundle,
    ) {
        outState.putString(INSTANCE, instance)
        super.onSaveInstanceState(outState)
    }

    override fun onStop() {
        if (listening) {
            unregisterReceiver(receiver)
            listening = false
        }
        record(event = "stop", fields = "finishing=$isFinishing changing=$isChangingConfigurations")
        super.onStop()
    }

    override fun onDestroy() {
        record(event = "destroy", fields = "finishing=$isFinishing changing=$isChangingConfigurations")
        super.onDestroy()
    }

    private fun record(
        event: String,
        fields: String = "",
    ) {
        Log.i(
            PROVENANCE_TAG,
            "panel=$event trace=${trace ?: "-"} instance=$instance sdk=${Build.VERSION.SDK_INT} $fields",
        )
    }
}
