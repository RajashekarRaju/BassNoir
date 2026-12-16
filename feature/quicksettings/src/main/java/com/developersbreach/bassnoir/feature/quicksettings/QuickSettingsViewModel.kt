package com.developersbreach.bassnoir.feature.quicksettings

import androidx.lifecycle.ViewModel
import com.developersbreach.bassnoir.core.ui.UiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class QuickSettingsViewModel : ViewModel() {

    private val mutableState = MutableStateFlow(QuickSettingsState())
    val state = mutableState.asStateFlow()

    fun onEvent(
        event: QuickSettingsEvent,
    ) {
        when (event) {
            QuickSettingsEvent.AddTile -> {
                mutableState.value = state.value.copy(
                    adding = true,
                    tileResult = UiText
                        .Resource(id = R.string.quicksettings_pending),
                )
            }

            is QuickSettingsEvent.TileResult -> {
                mutableState.value = state.value.copy(adding = false, tileResult = event.result.message())
            }
        }
    }
}
