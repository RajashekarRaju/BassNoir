package com.developersbreach.bassnoir.production.system

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat

internal class AndroidStatusNotificationSink(
    private val context: Context,
) : StatusNotificationSink {

    private val presentation = StatusNotificationPresentation(context = context)
    private var receiver: BroadcastReceiver? = null
    private var channelReady = false

    override fun observe(
        refresh: () -> Unit,
    ): Boolean {
        if (receiver != null) return true
        val observer = object : BroadcastReceiver() {

            override fun onReceive(
                context: Context,
                intent: Intent,
            ) {
                if (intent.action == Intent.ACTION_LOCALE_CHANGED) channelReady = false
                refresh()
            }
        }
        return try {
            ContextCompat.registerReceiver(
                context,
                observer,
                IntentFilter().apply {
                    addAction(NotificationManager.ACTION_APP_BLOCK_STATE_CHANGED)
                    addAction(NotificationManager.ACTION_NOTIFICATION_CHANNEL_BLOCK_STATE_CHANGED)
                    addAction(NotificationManager.ACTION_NOTIFICATION_CHANNEL_GROUP_BLOCK_STATE_CHANGED)
                    addAction(Intent.ACTION_LOCALE_CHANGED)
                },
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            receiver = observer
            true
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    override fun access(): NotificationAccess {
        if (!channelReady) {
            if (!attempt { presentation.createChannel() }) return NotificationAccess.Failed
            channelReady = true
        }
        val access = context.readNotificationAccess()
        return when {
            access.failed -> NotificationAccess.Failed
            access.enabled -> NotificationAccess.Allowed
            else -> NotificationAccess.Blocked
        }
    }

    override fun post(
        content: StatusNotificationContent,
    ): Boolean {
        return attempt {
            checkNotNull(context.getSystemService(NotificationManager::class.java))
                .notify(StatusId, presentation.build(content))
        }
    }

    override fun cancel(): Boolean {
        return attempt {
            checkNotNull(context.getSystemService(NotificationManager::class.java)).cancel(StatusId)
        }
    }

    override fun close() {
        val observer = receiver ?: return
        if (attempt { context.unregisterReceiver(observer) }) receiver = null
    }

    private fun attempt(
        action: () -> Unit,
    ): Boolean {
        return try {
            action()
            true
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        } catch (_: IllegalStateException) {
            false
        }
    }

    companion object {
        const val StatusId = 1001
    }
}
