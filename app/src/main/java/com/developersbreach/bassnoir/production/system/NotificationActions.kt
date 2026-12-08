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
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.PlaybackState
import com.developersbreach.bassnoir.production.domain.PlaybackStatus
import com.developersbreach.bassnoir.production.domain.PlaybackStore
import com.developersbreach.bassnoir.production.domain.RequestRecovery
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
        if (intent.getLongExtra(Generation, -1L) == store.state.value.processing.generation) {
            store.dispatch(PlaybackIntent.SetRequest(request = PlaybackRequest.Dormant))
        }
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

/** Presentation boundary for a future validated backend; production currently never posts it. */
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
        state: PlaybackState,
        showDepth: Boolean,
    ): Notification {
        val details = PendingIntent.getActivity(
            context,
            10,
            Intent(context, MainActivity::class.java).putExtra("open_service_status", true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val label = context.getString(
            when (state.status) {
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
            .format(state.requestedDepth / 100.0)
        val title = if (showDepth) {
            context.getString(R.string.notification_title_depth, label, percent)
        } else {
            label
        }
        val builder = Notification
            .Builder(context, Channel)
            .setSmallIcon(R.drawable.noir_tile)
            .setContentTitle(title)
            .setContentText(context.getString(R.string.notification_result_description))
            .setContentIntent(details)
            .addAction(
                Notification.Action
                    .Builder(null, context.getString(R.string.notification_details), details)
                    .build(),
            )
        if (state.requestRecovery == RequestRecovery.CanCancel) {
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
                            ).appendPath(state.processing.generation.toString())
                            .build(),
                    ).putExtra(
                        NotificationRevokeReceiver.ProcessToken,
                        NotificationRevokeReceiver.processToken,
                    ).putExtra(NotificationRevokeReceiver.Generation, state.processing.generation),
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
