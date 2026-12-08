package com.developersbreach.bassnoir.feature.quicksettings

enum class TileAddResult {
    Added,
    AlreadyAdded,
    NotAdded,
    Unavailable,
    Failed,
}

sealed interface QuickSettingsEvent {
    data object AddTile : QuickSettingsEvent

    data class TileResult(
        val result: TileAddResult,
    ) : QuickSettingsEvent
}
