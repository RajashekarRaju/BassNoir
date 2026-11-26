package com.developersbreach.bassnoir.feasibility.session

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.audiofx.AudioEffect
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.developersbreach.bassnoir.audio.session.diagRoute

internal class AndroidExternalSessionPlatform(private val context: Context) : ExternalSessionPlatform {
    private val audioManager get() = checkNotNull(context.getSystemService(AudioManager::class.java))
    private val handler = Handler(Looper.getMainLooper())

    override fun registerAnnouncements(receive: (RawAnnouncement) -> Unit): AutoCloseable {
        val filter = IntentFilter().apply { AnnouncementAction.entries.forEach { addAction(it.intentAction) } }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val action = AnnouncementAction.entries.firstOrNull { it.intentAction == intent.action } ?: return
                val senderPackage = if (Build.VERSION.SDK_INT >= 34) sentFromPackage else null
                val senderUid = if (Build.VERSION.SDK_INT >= 34) sentFromUid else null
                val delivery = when {
                    intent.component != null -> AnnouncementDelivery.EXPLICIT_COMPONENT
                    intent.`package` != null -> AnnouncementDelivery.PACKAGE_TARGETED
                    else -> AnnouncementDelivery.IMPLICIT
                }
                val received = System.currentTimeMillis()
                val event = try {
                    parseExtras(intent, action, delivery, received, senderPackage, senderUid)
                } catch (_: RuntimeException) {
                    RawAnnouncement(action, delivery, received, null, null, null, senderPackage, senderUid, true)
                }
                receive(event)
            }
        }
        ContextCompat.registerReceiver(context, receiver, filter, null, handler, ContextCompat.RECEIVER_EXPORTED)
        return AutoCloseable { context.unregisterReceiver(receiver) }
    }

    // Inspect only documented extras. Typed getters collapse wrong types into missing defaults.
    @Suppress("DEPRECATION")
    private fun parseExtras(
        intent: Intent, action: AnnouncementAction, delivery: AnnouncementDelivery,
        received: Long, senderPackage: String?, senderUid: Int?
    ): RawAnnouncement {
        val extras = intent.extras
        return RawAnnouncement(
            action, delivery, received, extras?.get(AudioEffect.EXTRA_AUDIO_SESSION),
            extras?.get(AudioEffect.EXTRA_PACKAGE_NAME), extras?.get(AudioEffect.EXTRA_CONTENT_TYPE),
            senderPackage, senderUid
        )
    }

    override fun registerPlayback(receive: (List<PlaybackAttributes>) -> Unit): AutoCloseable {
        val manager = audioManager
        val callback = object : AudioManager.AudioPlaybackCallback() {
            override fun onPlaybackConfigChanged(configs: List<AudioPlaybackConfiguration>) {
                receive(configs.toPublicAttributes())
            }
        }
        manager.registerAudioPlaybackCallback(callback, handler)
        return AutoCloseable { manager.unregisterAudioPlaybackCallback(callback) }
    }

    override fun playbackSnapshot(): List<PlaybackAttributes> =
        audioManager.activePlaybackConfigurations.toPublicAttributes()

    override fun expectedRoute(): String {
        if (Build.VERSION.SDK_INT < 33) return "unknown"
        return runCatching {
            val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
            val routes = audioManager.getAudioDevicesForAttributes(attributes)
            when (routes.size) {
                0 -> "unknown"
                1 -> "expected:${routes.single().diagRoute()}"
                else -> "expected:multiple"
            }
        }.getOrDefault("unknown")
    }

    private fun List<AudioPlaybackConfiguration>.toPublicAttributes() = map { config ->
        val attributes = config.audioAttributes
        PlaybackAttributes(attributes.usage, attributes.contentType, attributes.flags)
    }
}
