package com.developersbreach.bassnoir.production.system

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.developersbreach.bassnoir.BassNoirApplication
import com.developersbreach.bassnoir.R
import com.developersbreach.bassnoir.production.domain.PlaybackIntent
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.PlaybackState
import com.developersbreach.bassnoir.production.domain.PlaybackStore
import com.developersbreach.bassnoir.production.domain.RequestRecovery
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Android owns tile binding. This adapter never constructs an effect or an authoritative store. */
class BassNoirTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observation: Job? = null
    private val store get() = (application as BassNoirApplication).dependencies.get<PlaybackStore>()

    override fun onTileAdded() {
        super.onTileAdded()
        render(value = store.state.value)
    }

    override fun onTileRemoved() {
        observation?.cancel()
        observation = null
        super.onTileRemoved()
    }

    override fun onStartListening() {
        super.onStartListening()
        observation?.cancel()
        observation = scope.launch {
            store.state.collect {
                render(value = it)
            }
        }
    }

    override fun onStopListening() {
        observation?.cancel()
        observation = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        val current = store.state.value
        // Gated backend never accepts an enable request from this background entry point.
        if (current.requestRecovery == RequestRecovery.CanCancel) {
            store.dispatch(PlaybackIntent.SetRequest(request = PlaybackRequest.Dormant))
        }
        render(value = store.state.value)
    }

    private fun render(
        value: PlaybackState,
    ) {
        val tile = qsTile ?: return
        tile.label = getString(R.string.app_name)
        val presentation = value.toTilePresentation()
        tile.state = when (presentation.availability) {
            TileAvailability.Active -> Tile.STATE_ACTIVE
            TileAvailability.Inactive -> Tile.STATE_INACTIVE
            TileAvailability.Unavailable -> Tile.STATE_UNAVAILABLE
        }
        tile.subtitle = getString(presentation.label)
        tile.contentDescription = getString(R.string.tile_description, tile.subtitle)
        tile.updateTile()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
