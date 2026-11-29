package com.developersbreach.bassnoir.feasibility.ui

import android.Manifest
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.developersbreach.bassnoir.audio.session.ProbeMode
import com.developersbreach.bassnoir.audio.session.diagRoute
import com.developersbreach.bassnoir.feasibility.diagnostics.AutomatedDiagnostics
import com.developersbreach.bassnoir.feasibility.diagnostics.BASS_DIAG_TAG
import com.developersbreach.bassnoir.feasibility.diagnostics.ProbeDiagnostics
import com.developersbreach.bassnoir.feasibility.probe.AndroidAudioProbe
import com.developersbreach.bassnoir.feasibility.probe.AudioProbeController
import com.developersbreach.bassnoir.feasibility.visualization.AudioSpectrumMonitor
import com.developersbreach.bassnoir.ui.theme.BassNoirTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

open class FeasibilityActivity : ComponentActivity() {

    private val diagnostics by lazy {
        if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            ProbeDiagnostics(sink = { Log.d(BASS_DIAG_TAG, it) }, expectedRoute = ::expectedMediaRoute)
        } else {
            ProbeDiagnostics()
        }
    }
    private val spectrumMonitor by lazy { AudioSpectrumMonitor(diagnostics) }
    private val audioProbe by lazy {
        AudioProbeController(AndroidAudioProbe(diagnostics = diagnostics), diagnostics, spectrumMonitor)
    }
    private val automatedDiagnostics by lazy {
        if (diagnostics.enabled) {
            AutomatedDiagnostics(lifecycleScope, audioProbe, spectrumMonitor.state, { spectrumMonitor.isCapturing }, diagnostics)
        } else {
            null
        }
    }
    private val recordAudioGranted = MutableStateFlow(false)
    private var permissionRequested = false
    private val spectrumPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        recordAudioGranted.value = it
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        diagnostics.event("TEST_CONTEXT", audioProbe.state.value.selectedSessionId) {
            "action=start sdk=${Build.VERSION.SDK_INT} model=\"${Build.MODEL}\""
        }
        permissionRequested = savedInstanceState?.getBoolean("spectrumPermissionRequested") == true
        refreshSpectrumPermission()
        enableEdgeToEdge()
        setContent {
            BassNoirTheme(darkTheme = true, dynamicColor = false) {
                AudioProbeScreen(audioProbe, spectrumMonitor.state, automatedDiagnostics) {
                    ExternalSessionDiscoveryLab(lifecycle, audioProbe, recordAudioGranted, ::expectedMediaRoute)
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                val targets = audioProbe.state.map { it.mode to it.spectrumTarget.takeUnless { _ -> it.externalLabReserved } }.distinctUntilChanged()
                combine(targets, recordAudioGranted) { target, granted -> target to granted }
                    .collectLatest { (target, granted) ->
                        val (mode, spectrumTarget) = target
                        when {
                            spectrumTarget == null -> spectrumMonitor.clear()
                            !granted -> {
                                spectrumMonitor.requirePermission()
                                if (!permissionRequested) {
                                    permissionRequested = true
                                    spectrumPermission.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                            else -> {
                                spectrumMonitor.clear()
                                if (mode == ProbeMode.EXTERNAL) delay(250)
                                spectrumMonitor.capture(spectrumTarget, audioProbe.state)
                            }
                        }
                    }
            }
        }
    }

    override fun onStart() {
        refreshSpectrumPermission()
        super.onStart()
        automatedDiagnostics?.refreshRoute()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("spectrumPermissionRequested", permissionRequested)
    }

    override fun onStop() {
        automatedDiagnostics?.cancel("activity_stopped")
        audioProbe.stop()
        super.onStop()
    }

    private fun refreshSpectrumPermission() {
        recordAudioGranted.value = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun expectedMediaRoute(): String {
        if (Build.VERSION.SDK_INT < 33) return "unknown"
        val media = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        return getSystemService(AudioManager::class.java)?.getAudioDevicesForAttributes(media)
            ?.takeIf { it.isNotEmpty() }?.joinToString(",", prefix = "expected:") { it.diagRoute() } ?: "unknown"
    }
}
