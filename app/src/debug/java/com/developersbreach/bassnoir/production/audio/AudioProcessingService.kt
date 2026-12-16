package com.developersbreach.bassnoir.production.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.net.toUri
import com.developersbreach.bassnoir.BassNoirApplication
import com.developersbreach.bassnoir.MainActivity
import com.developersbreach.bassnoir.R
import com.developersbreach.bassnoir.production.domain.PlaybackIntent
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.PlaybackStore
import com.developersbreach.bassnoir.production.system.ExpectedMediaOutput
import com.developersbreach.bassnoir.production.system.noirStyle

class AudioProcessingService : Service() {

    private val graph get() = (application as BassNoirApplication).dependencies
    private var observingRoute = false
    private var serviceGeneration: Long? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        val host = graph.get<AudioExecutionHost>()
        val generation = intent?.getLongExtra("generation", -1) ?: -1
        val state = graph.get<PlaybackStore>().state.value
        if (host.expectedGeneration != generation || state.processing.generation != generation ||
            state.request != PlaybackRequest.Awakened
        ) {
            if (host.expectedGeneration == null) stopSelf(startId)
            return START_NOT_STICKY
        }
        serviceGeneration = generation
        try {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(
                    "audio_execution",
                    getString(R.string.audio_execution_channel),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    setSound(null, null)
                    enableVibration(false)
                    setShowBadge(false)
                },
            )
            val details = PendingIntent.getActivity(
                this,
                72,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val disable = PendingIntent.getBroadcast(
                this,
                73,
                Intent(
                    this,
                    AudioStopReceiver::class.java,
                ).setData("bassnoir-audio://stop/${host.token}/$generation".toUri())
                    .putExtra("generation", generation)
                    .putExtra("token", host.token),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val notification = Notification
                .Builder(this, "audio_execution")
                .setSmallIcon(R.drawable.noir_tile)
                .noirStyle(
                    context = this,
                    title = getString(R.string.audio_execution_title),
                    body = getString(R.string.audio_execution_body),
                ).setContentTitle(getString(R.string.audio_execution_title))
                .setContentText(getString(R.string.audio_execution_body))
                .setContentIntent(details)
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .addAction(Notification.Action.Builder(null, getString(R.string.audio_execution_stop), disable).build())
                .build()
            ServiceCompat.startForeground(
                this,
                72,
                notification,
                if (Build.VERSION.SDK_INT >= 34) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                } else {
                    0
                },
            )
            if (!observingRoute) {
                graph.get<ExpectedMediaOutput>().start()
                observingRoute = true
            }
            host.confirm(generation)
        } catch (_: RuntimeException) {
            host.lost(generation)
            graph.get<PlaybackStore>().dispatch(PlaybackIntent.CancelRequest(generation = generation))
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(
        rootIntent: Intent?,
    ) {
        serviceGeneration?.let { generation ->
            graph.get<PlaybackStore>().dispatch(PlaybackIntent.CancelRequest(generation = generation))
        }
        stopSelf()
    }

    override fun onDestroy() {
        val host = graph.get<AudioExecutionHost>()
        val state = graph.get<PlaybackStore>().state.value
        if (host.expectedGeneration == serviceGeneration && state.request == PlaybackRequest.Awakened &&
            state.processing.generation == serviceGeneration
        ) {
            graph.get<PlaybackStore>().dispatch(PlaybackIntent.CancelRequest(generation = state.processing.generation))
        }
        host.lost(serviceGeneration)
        if (observingRoute) graph.get<ExpectedMediaOutput>().stop()
        super.onDestroy()
    }

    override fun onBind(
        intent: Intent?,
    ): IBinder? {
        return null
    }
}
