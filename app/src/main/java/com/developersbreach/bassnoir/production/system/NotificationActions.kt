package com.developersbreach.bassnoir.production.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.developersbreach.bassnoir.BassNoirApplication
import com.developersbreach.bassnoir.MainActivity
import com.developersbreach.bassnoir.R
import com.developersbreach.bassnoir.production.domain.PlaybackIntent
import com.developersbreach.bassnoir.production.domain.PlaybackStatus
import com.developersbreach.bassnoir.production.domain.PlaybackStore
import java.text.NumberFormat
import java.util.UUID

/** Non-exported. Stale notification actions cannot affect a newer request generation. */
class NotificationRevokeReceiver : BroadcastReceiver() {

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != RevokeAction || !intent.hasExtra(Generation) ||
            intent.getStringExtra(ProcessToken) != processToken
        ) {
            return
        }
        val store = (context.applicationContext as BassNoirApplication).dependencies.get<PlaybackStore>()
        store.dispatch(PlaybackIntent.CancelRequest(generation = intent.getLongExtra(Generation, -1L)))
    }

    internal companion object {
        const val RevokeAction = "com.developersbreach.bassnoir.REVOKE_REQUEST"
        const val Generation = "request_generation"
        const val ProcessToken = "process_token"
        val processToken: String = UUID
            .randomUUID()
            .toString()
    }
}

/** Dismissal closes presentation for this generation without changing the audio request. */
class NotificationDismissReceiver : BroadcastReceiver() {

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != DismissAction || !intent.hasExtra(NotificationRevokeReceiver.Generation) ||
            intent.getStringExtra(NotificationRevokeReceiver.ProcessToken) != NotificationRevokeReceiver.processToken
        ) {
            return
        }
        (context.applicationContext as BassNoirApplication)
            .dependencies
            .get<StatusNotificationCoordinator>()
            .dismiss(intent.getLongExtra(NotificationRevokeReceiver.Generation, -1L))
    }

    internal companion object {
        const val DismissAction = "com.developersbreach.bassnoir.DISMISS_STATUS"
    }
}

/** Native Android presentation of confirmed store status; never activates processing. */
internal class StatusNotificationPresentation(
    private val context: Context,
) {

    fun createChannel() {
        context
            .getSystemService(NotificationManager::class.java)
            ?.createNotificationChannel(
                NotificationChannel(
                    Channel,
                    context.getString(R.string.notification_channel),
                    NotificationManager.IMPORTANCE_LOW,
                ),
            )
    }

    fun build(
        content: StatusNotificationContent,
    ): Notification {
        val details = PendingIntent.getActivity(
            context,
            10,
            Intent(context, MainActivity::class.java).putExtra("open_service_status", true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val label = context.getString(
            when (content.status) {
                PlaybackStatus.Awakened -> R.string.tile_active
                PlaybackStatus.Dormant -> R.string.tile_off
                PlaybackStatus.Unavailable -> R.string.tile_unavailable
                PlaybackStatus.Releasing -> R.string.tile_releasing
                PlaybackStatus.Interrupted -> R.string.tile_interrupted
                PlaybackStatus.Waiting -> R.string.tile_waiting
                PlaybackStatus.Awakening -> R.string.tile_starting
            },
        )
        val percent = NumberFormat
            .getPercentInstance(context.resources.configuration.locales[0])
            .format((content.depth ?: 0) / 100.0)
        val title = if (content.depth != null) {
            context.getString(R.string.notification_title_depth, label, percent)
        } else {
            label
        }
        val dismissalIdentity = Uri
            .Builder()
            .scheme("bassnoir")
            .authority("dismiss")
            .appendPath(NotificationRevokeReceiver.processToken)
            .appendPath(content.generation.toString())
            .build()
        val builder = Notification
            .Builder(context, Channel)
            .setSmallIcon(R.drawable.noir_tile)
            .noirStyle(
                context = context,
                title = title,
                body = context.getString(content.bodyResource()),
                interrupted = content.status == PlaybackStatus.Interrupted,
            ).setContentTitle(title)
            .setContentText(context.getString(content.bodyResource()))
            .setCategory(Notification.CATEGORY_STATUS)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setAutoCancel(false)
            .setTimeoutAfter(StatusNotificationCoordinator.LeaseMillis)
            .setDeleteIntent(
                PendingIntent.getBroadcast(
                    context,
                    12,
                    Intent(context, NotificationDismissReceiver::class.java)
                        .setAction(NotificationDismissReceiver.DismissAction)
                        .setData(dismissalIdentity)
                        .putExtra(NotificationRevokeReceiver.ProcessToken, NotificationRevokeReceiver.processToken)
                        .putExtra(NotificationRevokeReceiver.Generation, content.generation),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            ).setContentIntent(details)
            .addAction(
                Notification.Action
                    .Builder(null, context.getString(R.string.notification_details), details)
                    .build(),
            )
        if (content.canDisable) {
            val revoke = PendingIntent.getBroadcast(
                context,
                11,
                Intent(
                    context,
                    NotificationRevokeReceiver::class.java,
                ).setAction(NotificationRevokeReceiver.RevokeAction)
                    .setData(
                        Uri
                            .Builder()
                            .scheme("bassnoir")
                            .authority("notification")
                            .appendPath(
                                NotificationRevokeReceiver.processToken,
                            ).appendPath(content.generation.toString())
                            .build(),
                    ).putExtra(
                        NotificationRevokeReceiver.ProcessToken,
                        NotificationRevokeReceiver.processToken,
                    ).putExtra(NotificationRevokeReceiver.Generation, content.generation),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(
                Notification.Action
                    .Builder(null, context.getString(R.string.notification_disable), revoke)
                    .build(),
            )
        }
        return builder.build()
    }

    companion object {
        const val Channel = "bass_noir_status"
    }
}

internal fun StatusNotificationContent.bodyResource(): Int {
    return when (status) {
        PlaybackStatus.Dormant -> R.string.notification_body_dormant
        PlaybackStatus.Awakening -> R.string.notification_body_awakening
        PlaybackStatus.Awakened -> R.string.notification_body_awakened
        PlaybackStatus.Waiting -> R.string.notification_body_waiting
        PlaybackStatus.Unavailable -> R.string.notification_body_unavailable
        PlaybackStatus.Releasing -> R.string.notification_body_releasing
        PlaybackStatus.Interrupted -> R.string.notification_body_interrupted
    }
}
