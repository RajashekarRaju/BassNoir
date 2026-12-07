package com.developersbreach.bassnoir.production.system

import com.developersbreach.bassnoir.R
import com.developersbreach.bassnoir.production.domain.*

internal enum class TileAvailability { Active, Inactive, Unavailable }
internal data class TilePresentation(val availability: TileAvailability, val label: Int)

internal fun PlaybackState.toTilePresentation() = TilePresentation(
    availability = when {
        status == PlaybackStatus.Awakened -> TileAvailability.Active
        processing.availability == Availability.Unavailable || processing.availability == Availability.Unsupported ||
            requestRecovery == RequestRecovery.CleanupFailed || requestRecovery == RequestRecovery.AwaitingCleanup -> TileAvailability.Unavailable
        else -> TileAvailability.Inactive
    },
    label = when (status) {
        PlaybackStatus.Awakened -> R.string.tile_active
        PlaybackStatus.Dormant -> if (processing.availability == Availability.Unavailable || processing.availability == Availability.Unsupported)
            R.string.tile_unavailable else R.string.tile_off
        PlaybackStatus.Unavailable -> R.string.tile_unavailable
        PlaybackStatus.Releasing -> R.string.tile_releasing
        PlaybackStatus.Interrupted -> R.string.tile_interrupted
        PlaybackStatus.Waiting -> R.string.tile_waiting
        PlaybackStatus.Awakening -> R.string.tile_starting
    },
)
