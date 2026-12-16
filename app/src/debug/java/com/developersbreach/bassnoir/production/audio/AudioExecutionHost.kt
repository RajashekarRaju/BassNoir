package com.developersbreach.bassnoir.production.audio

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Only a visible user interaction can start execution. The service never restores a request. */
internal class AudioExecutionHost(
    private val context: Context,
) {

    var activityVisible = false
    val token: String = UUID.randomUUID().toString()
    private val mutableReady = MutableStateFlow<Long?>(null)
    val ready = mutableReady.asStateFlow()
    var expectedGeneration: Long? = null
        private set

    fun start(
        generation: Long,
    ): Boolean {
        if (!activityVisible) return false
        expectedGeneration = generation
        return try {
            ContextCompat.startForegroundService(
                context,
                Intent(context, AudioProcessingService::class.java).putExtra("generation", generation),
            )
            true
        } catch (_: RuntimeException) {
            expectedGeneration = null
            false
        }
    }

    fun confirm(
        generation: Long,
    ) {
        if (expectedGeneration == generation) mutableReady.value = generation
    }

    fun stop() {
        expectedGeneration = null
        mutableReady.value = null
        context.stopService(Intent(context, AudioProcessingService::class.java))
    }

    fun lost(
        generation: Long? = null,
    ) {
        if (generation == null || mutableReady.value == generation) mutableReady.value = null
    }
}
