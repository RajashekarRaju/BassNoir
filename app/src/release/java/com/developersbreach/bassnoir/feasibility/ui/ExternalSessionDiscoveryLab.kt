package com.developersbreach.bassnoir.feasibility.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import com.developersbreach.bassnoir.feasibility.probe.AudioProbeController
import kotlinx.coroutines.flow.StateFlow

@Composable
internal fun ExternalSessionDiscoveryLab(
    lifecycle: Lifecycle, probe: AudioProbeController, recordAudioGranted: StateFlow<Boolean>,
    expectedRoute: () -> String
) = Unit
