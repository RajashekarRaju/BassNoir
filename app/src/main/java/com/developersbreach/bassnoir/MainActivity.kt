package com.developersbreach.bassnoir

import android.os.Bundle
import android.content.Intent
import androidx.compose.runtime.mutableStateOf
import com.developersbreach.bassnoir.core.navigation.NoirRoute
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import com.developersbreach.bassnoir.production.ui.BassNoirApp


class MainActivity : ComponentActivity() {
    private val nativeDestination = mutableStateOf<NoirRoute?>(null)
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        nativeDestination.value = nativeRoute(intent)
    }
    private fun nativeRoute(value: Intent): NoirRoute? = when {
        value.action == "android.service.quicksettings.action.QS_TILE_PREFERENCES" -> NoirRoute.QuickSettings
        value.getBooleanExtra("open_service_status", false) -> NoirRoute.ServiceStatus
        else -> null
    }

    override fun onStart() {
        super.onStart()
        (application as BassNoirApplication).dependencies.get<com.developersbreach.bassnoir.production.system.ExpectedMediaOutput>().start()
    }
    override fun onStop() {
        (application as BassNoirApplication).dependencies.get<com.developersbreach.bassnoir.production.system.ExpectedMediaOutput>().stop()
        super.onStop()
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        nativeDestination.value = nativeRoute(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        val graph = (application as BassNoirApplication).graph
        setContent {
            val lifecycleState by lifecycle.currentStateFlow.collectAsState()
            BassNoirApp(graph, motion = lifecycleState.isAtLeast(Lifecycle.State.RESUMED), nativeDestination = nativeDestination.value,
                onNativeDestinationHandled = {
                    nativeDestination.value = null
                    intent.removeExtra("open_service_status")
                    if (intent.action == "android.service.quicksettings.action.QS_TILE_PREFERENCES") intent.action = Intent.ACTION_MAIN
                })
        }
    }
}
