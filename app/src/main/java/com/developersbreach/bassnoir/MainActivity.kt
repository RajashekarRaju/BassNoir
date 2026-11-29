package com.developersbreach.bassnoir

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import com.developersbreach.bassnoir.production.ui.BassNoirApp


class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        val graph = (application as BassNoirApplication).graph
        setContent {
            val lifecycleState by lifecycle.currentStateFlow.collectAsState()
            BassNoirApp(graph, motion = lifecycleState.isAtLeast(Lifecycle.State.RESUMED))
        }
    }
}
