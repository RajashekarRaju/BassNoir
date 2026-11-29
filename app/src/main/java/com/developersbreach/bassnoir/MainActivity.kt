package com.developersbreach.bassnoir

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.flowWithLifecycle
import com.developersbreach.bassnoir.production.ui.BassNoirApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        val store = (application as BassNoirApplication).playbackStore
        val initialState = store.state.value
        val visibleState = store.state.flowWithLifecycle(lifecycle)
        setContent {
            val state by visibleState.collectAsState(initial = initialState)
            val lifecycleState by lifecycle.currentStateFlow.collectAsState()
            BassNoirApp(state, store::dispatch, motion = lifecycleState.isAtLeast(Lifecycle.State.RESUMED))
        }
    }
}
