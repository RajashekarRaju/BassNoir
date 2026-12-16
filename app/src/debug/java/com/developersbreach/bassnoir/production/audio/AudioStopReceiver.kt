package com.developersbreach.bassnoir.production.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.developersbreach.bassnoir.BassNoirApplication
import com.developersbreach.bassnoir.production.domain.PlaybackIntent
import com.developersbreach.bassnoir.production.domain.PlaybackStore

class AudioStopReceiver : BroadcastReceiver() {

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val graph = (context.applicationContext as BassNoirApplication).dependencies
        val host = graph.get<AudioExecutionHost>()
        val generation = intent.getLongExtra("generation", -1)
        if (intent.getStringExtra("token") == host.token && generation == host.expectedGeneration) {
            graph.get<PlaybackStore>().dispatch(PlaybackIntent.CancelRequest(generation = generation))
        }
    }
}
