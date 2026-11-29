package com.developersbreach.bassnoir

import android.app.Application
import com.developersbreach.bassnoir.production.backend.UnavailablePlaybackBackend
import com.developersbreach.bassnoir.production.domain.PlaybackStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class BassNoirApplication : Application() {
    internal val playbackStore by lazy {
        PlaybackStore(
            backend = UnavailablePlaybackBackend(),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
        )
    }
}
