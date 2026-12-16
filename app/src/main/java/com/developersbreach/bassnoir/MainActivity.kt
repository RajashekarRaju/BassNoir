package com.developersbreach.bassnoir

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import com.developersbreach.bassnoir.core.navigation.NoirRoute
import com.developersbreach.bassnoir.di.variantActivityVisibility
import com.developersbreach.bassnoir.production.system.ExpectedMediaOutput
import com.developersbreach.bassnoir.production.system.StatusNotificationCoordinator
import com.developersbreach.bassnoir.production.ui.BassNoirApp

class MainActivity : ComponentActivity() {

    private val nativeDestination = mutableStateOf<NoirRoute?>(null)

    override fun onNewIntent(
        intent: Intent,
    ) {
        super.onNewIntent(intent)
        setIntent(intent)
        nativeDestination.value = nativeRoute(value = intent)
    }

    private fun nativeRoute(
        value: Intent,
    ): NoirRoute? {
        return when {
            value.action == "android.service.quicksettings.action.QS_TILE_PREFERENCES" -> NoirRoute.QuickSettings
            value.getBooleanExtra("open_service_status", false) -> NoirRoute.ServiceStatus
            else -> null
        }
    }

    override fun onResume() {
        super.onResume()
        (application as BassNoirApplication).dependencies.get<StatusNotificationCoordinator>().refresh()
    }

    override fun onStart() {
        super.onStart()
        variantActivityVisibility(graph = (application as BassNoirApplication).dependencies, visible = true)
        (application as BassNoirApplication)
            .dependencies
            .get<ExpectedMediaOutput>()
            .start()
    }

    override fun onStop() {
        variantActivityVisibility(graph = (application as BassNoirApplication).dependencies, visible = false)
        (application as BassNoirApplication)
            .dependencies
            .get<ExpectedMediaOutput>()
            .stop()
        super.onStop()
    }

    override fun onCreate(
        savedInstanceState: Bundle?,
    ) {
        super.onCreate(savedInstanceState)
        nativeDestination.value = nativeRoute(value = intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val graph = (application as BassNoirApplication).graph
        graph.koin.get<StatusNotificationCoordinator>().start()
        setContent {
            val lifecycleState by lifecycle.currentStateFlow.collectAsState()
            BassNoirApp(
                graph = graph,
                motion = lifecycleState.isAtLeast(Lifecycle.State.RESUMED),
                nativeDestination = nativeDestination.value,
                onNativeDestinationHandled = {
                    nativeDestination.value = null
                    intent.removeExtra("open_service_status")
                    if (intent.action == "android.service.quicksettings.action.QS_TILE_PREFERENCES") {
                        intent.action = Intent.ACTION_MAIN
                    }
                },
            )
        }
    }
}
