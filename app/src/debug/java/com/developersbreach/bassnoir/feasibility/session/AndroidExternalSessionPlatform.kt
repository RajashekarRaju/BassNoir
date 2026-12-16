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

internal class AndroidExternalSessionPlatform(
    private val context: Context,
) : ExternalSessionPlatform {

    private val audioManager get() = checkNotNull(context.getSystemService(AudioManager::class.java))
    private val handler = Handler(Looper.getMainLooper())

    override fun registerAnnouncements(
        receive: (RawAnnouncement) -> Unit,
    ): AutoCloseable {
        val filter = IntentFilter().apply {
            AnnouncementAction.entries.forEach {
                addAction(it.intentAction)
            }
        }
        val receiver = object : BroadcastReceiver() {

            override fun onReceive(
                context: Context,
                intent: Intent,
            ) {
                readAnnouncement(intent)?.let(receive)
            }
        }
        ContextCompat.registerReceiver(context, receiver, filter, null, handler, ContextCompat.RECEIVER_EXPORTED)
        return AutoCloseable {
            context.unregisterReceiver(receiver)
        }
    }

    override fun registerPlayback(
        receive: (List<PlaybackAttributes>) -> Unit,
    ): AutoCloseable {
        val manager = audioManager
        val callback = object : AudioManager.AudioPlaybackCallback() {

            override fun onPlaybackConfigChanged(
                configs: List<AudioPlaybackConfiguration>,
            ) {
                receive(configs.toPublicAttributes())
            }
        }
        manager.registerAudioPlaybackCallback(callback, handler)
        return AutoCloseable {
            manager.unregisterAudioPlaybackCallback(callback)
        }
    }

    override fun playbackSnapshot(): List<PlaybackAttributes> {
        return audioManager.activePlaybackConfigurations.toPublicAttributes()
    }

    override fun expectedRoute(): String {
        if (Build.VERSION.SDK_INT < 33) return "unknown"
        return runCatching {
            val attributes = AudioAttributes
                .Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val routes = audioManager.getAudioDevicesForAttributes(attributes)
            when (routes.size) {
                0 -> "unknown"
                1 -> "expected:${routes.single().diagRoute()}"
                else -> "expected:multiple"
            }
        }.getOrDefault("unknown")
    }

    private fun List<AudioPlaybackConfiguration>.toPublicAttributes(): List<PlaybackAttributes> {
        return map { config ->
            val attributes = config.audioAttributes
            PlaybackAttributes(usage = attributes.usage, contentType = attributes.contentType, flags = attributes.flags)
        }
    }
}

// Inspect only documented extras. Typed getters collapse wrong types into missing defaults.
@Suppress("DEPRECATION")
internal fun BroadcastReceiver.readAnnouncement(
    intent: Intent,
): RawAnnouncement? {
    val action = AnnouncementAction.entries.firstOrNull { it.intentAction == intent.action } ?: return null
    val senderPackage = if (Build.VERSION.SDK_INT >= 34) sentFromPackage else null
    val senderUid = if (Build.VERSION.SDK_INT >= 34) sentFromUid else null
    val delivery = when {
        intent.component != null -> AnnouncementDelivery.EXPLICIT_COMPONENT
        intent.`package` != null -> AnnouncementDelivery.PACKAGE_TARGETED
        else -> AnnouncementDelivery.IMPLICIT
    }
    val received = System.currentTimeMillis()
    return try {
        val extras = intent.extras
        RawAnnouncement(
            action = action,
            delivery = delivery,
            receivedAtMs = received,
            session = extras?.get(AudioEffect.EXTRA_AUDIO_SESSION),
            reportedPackage = extras?.get(AudioEffect.EXTRA_PACKAGE_NAME),
            content = extras?.get(AudioEffect.EXTRA_CONTENT_TYPE),
            senderPackage = senderPackage,
            senderUid = senderUid,
        )
    } catch (_: RuntimeException) {
        RawAnnouncement(
            action = action,
            delivery = delivery,
            receivedAtMs = received,
            session = null,
            reportedPackage = null,
            content = null,
            senderPackage = senderPackage,
            senderUid = senderUid,
            unreadableExtras = true,
        )
    }
}
