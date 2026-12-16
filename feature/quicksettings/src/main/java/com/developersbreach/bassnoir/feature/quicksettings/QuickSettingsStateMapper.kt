package com.developersbreach.bassnoir.feature.quicksettings

import com.developersbreach.bassnoir.core.ui.UiText

internal fun TileAddResult.message(): UiText.Resource {
    return UiText.Resource(
        id = when (this) {
            TileAddResult.Added -> R.string.quicksettings_added
            TileAddResult.AlreadyAdded -> R.string.quicksettings_already_added
            TileAddResult.NotAdded -> R.string.quicksettings_not_added
            TileAddResult.Unavailable -> R.string.quicksettings_manual
            TileAddResult.Failed -> R.string.quicksettings_failed
        },
    )
}
