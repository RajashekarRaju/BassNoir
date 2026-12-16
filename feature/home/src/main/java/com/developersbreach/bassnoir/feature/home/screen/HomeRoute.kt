package com.developersbreach.bassnoir.feature.home.screen

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.developersbreach.bassnoir.core.navigation.NoirRoute
import com.developersbreach.bassnoir.feature.home.HomeEffect
import com.developersbreach.bassnoir.feature.home.HomeEvent
import com.developersbreach.bassnoir.feature.home.HomeViewModel

@Composable
fun HomeRoute(
    viewModel: HomeViewModel,
    motion: Boolean,
    navigate: ((NoirRoute) -> Unit)?,
) {
    val context = LocalContext.current

    fun monitoringGranted(): Boolean {
        return context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
    LifecycleResumeEffect(viewModel) {
        viewModel.monitoringSnapshot(monitoringGranted())
        onPauseOrDispose {}
    }
    val monitoring = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.monitoringResult(monitoringGranted())
    }
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                HomeEffect.RequestMonitoringPermission -> {
                    try {
                        monitoring.launch(Manifest.permission.RECORD_AUDIO)
                    } catch (_: RuntimeException) {
                        viewModel.monitoringLaunchFailed()
                    }
                }
            }
        }
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    HomeScreen(state = state, motion = motion, showSettings = navigate != null) { event ->
        when (event) {
            HomeEvent.OpenSettings -> {
                navigate?.invoke(NoirRoute.Settings)
            }

            HomeEvent.OpenMonitoringSettings -> {
                try {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            "package:${context.packageName}".toUri(),
                        ),
                    )
                } catch (_: RuntimeException) {
                    viewModel.monitoringLaunchFailed()
                }
            }

            HomeEvent.ToggleRequest -> {
                viewModel.activate(monitoringGranted())
            }

            HomeEvent.FinishDepth, HomeEvent.RetryPreferences, is HomeEvent.ChangeDepth -> {
                viewModel
                    .onEvent(event)
            }
        }
    }
}
