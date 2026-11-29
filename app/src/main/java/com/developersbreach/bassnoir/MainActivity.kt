package com.developersbreach.bassnoir

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.developersbreach.bassnoir.production.ui.DestinationModels
import com.developersbreach.bassnoir.production.ui.BassNoirApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        val store = (application as BassNoirApplication).playbackStore
        val models = ViewModelProvider.create(this, viewModelFactory {
            initializer { DestinationModels(store) }
        })[DestinationModels::class]
        setContent {
            val lifecycleState by lifecycle.currentStateFlow.collectAsState()
            BassNoirApp(models, motion = lifecycleState.isAtLeast(Lifecycle.State.RESUMED))
        }
    }
}
