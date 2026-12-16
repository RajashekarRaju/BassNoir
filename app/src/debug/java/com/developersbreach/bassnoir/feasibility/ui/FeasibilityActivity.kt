package com.developersbreach.bassnoir.feasibility.ui

import android.Manifest
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.developersbreach.bassnoir.BassNoirApplication
import com.developersbreach.bassnoir.audio.session.ProbeMode
import com.developersbreach.bassnoir.audio.session.diagRoute
import com.developersbreach.bassnoir.feasibility.di.DiagnosticInputs
import com.developersbreach.bassnoir.feasibility.di.DiagnosticSession
import com.developersbreach.bassnoir.ui.theme.BassNoirTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.core.parameter.parametersOf

open class FeasibilityActivity : ComponentActivity() {

    private val session by lazy {
        val inputs = DiagnosticInputs(
            scope = lifecycleScope,
            debuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0,
            expectedRoute = ::expectedMediaRoute,
        )
        (application as BassNoirApplication).dependencies.get<DiagnosticSession> {
            parametersOf(inputs)
        }
    }
    private val diagnostics get() = session.diagnostics
    private val spectrumMonitor get() = session.spectrum
    private val audioProbe get() = session.audio
    private val automatedDiagnostics get() = session.automation
    private val recordAudioGranted = MutableStateFlow(false)
    private var permissionRequested = false
    private val spectrumPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        recordAudioGranted.value = it
    }

    override fun onCreate(
        savedInstanceState: Bundle?,
    ) {
        super.onCreate(savedInstanceState)
        diagnostics.event("TEST_CONTEXT", audioProbe.state.value.selectedSessionId) {
            "action=start sdk=${Build.VERSION.SDK_INT} model=\"${Build.MODEL}\""
        }
        permissionRequested = savedInstanceState?.getBoolean("spectrumPermissionRequested") == true
        refreshSpectrumPermission()
        enableEdgeToEdge()
        setContent {
            BassNoirTheme(darkTheme = true, dynamicColor = false) {
                AudioProbeScreen(
                    controller = audioProbe,
                    spectrum = spectrumMonitor.state,
                    diagnostics = automatedDiagnostics,
                ) {
                    ExternalSessionDiscoveryLab(
                        lifecycle = lifecycle,
                        probe = audioProbe,
                        recordAudioGranted = recordAudioGranted,
                        expectedRoute = ::expectedMediaRoute,
                    )
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                val targets = audioProbe.state
                    .map {
                        it.mode to
                            it.spectrumTarget.takeUnless { _ -> it.externalLabReserved }
                    }.distinctUntilChanged()
                combine(targets, recordAudioGranted) { target, granted -> target to granted }
                    .collectLatest { (target, granted) ->
                        val (mode, spectrumTarget) = target
                        when {
                            spectrumTarget == null -> {
                                spectrumMonitor.clear()
                            }

                            !granted -> {
                                spectrumMonitor.requirePermission()
                                if (!permissionRequested) {
                                    permissionRequested = true
                                    spectrumPermission.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }

                            else -> {
                                spectrumMonitor.clear()
                                if (mode == ProbeMode.EXTERNAL) {
                                    delay(250)
                                }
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

    override fun onSaveInstanceState(
        outState: Bundle,
    ) {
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
        val media = AudioAttributes
            .Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        return getSystemService(AudioManager::class.java)
            ?.getAudioDevicesForAttributes(media)
            ?.takeIf { it.isNotEmpty() }
            ?.joinToString(",", prefix = "expected:") { it.diagRoute() } ?: "unknown"
    }
}
