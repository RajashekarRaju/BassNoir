package com.developersbreach.bassnoir.production.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat

internal class PlayerSessionSource(
    private val context: Context,
    private val onClosed: (Int, String) -> Unit,
    private val onOpened: (Int, String) -> Unit,
) : AutoCloseable {

    private val lease = PlayerSessionLease()
    private val audio = context.getSystemService(AudioManager::class.java)
    private val receiver = object : BroadcastReceiver() {

        override fun onReceive(
            context: Context,
            intent: Intent,
        ) {
            try {
                val id = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1)
                val owner = intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME) ?: return
                val sender = if (Build.VERSION.SDK_INT >= 34) sentFromPackage else null
                if (sender != null && sender != owner) return
                when (intent.action) {
                    AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> {
                        lease.opened(id, owner)
                        onOpened(id, owner)
                    }

                    AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> {
                        if (lease.closed(id, owner)) onClosed(id, owner)
                    }
                }
            } catch (_: RuntimeException) {
                // Invalid or unreadable exported protocol input grants no eligibility.
            }
        }
    }

    init {
        val filter = IntentFilter(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION).apply {
            addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            null,
            Handler(Looper.getMainLooper()),
            ContextCompat.RECEIVER_EXPORTED,
        )
    }

    fun arm(): Int? {
        return lease.arm(audio.activePlaybackConfigurations.size)
    }

    fun solePlayingClaim(): Pair<Int, String>? {
        val id = lease.soleSession() ?: return null
        if (audio.activePlaybackConfigurations.size != 1) return null
        return id to checkNotNull(lease.owner(id))
    }

    fun owner(
        id: Int,
    ): String? {
        return lease.owner(id)
    }

    fun current(): Boolean {
        return lease.current(audio.activePlaybackConfigurations.size)
    }

    override fun close() {
        context.unregisterReceiver(receiver)
    }
}
