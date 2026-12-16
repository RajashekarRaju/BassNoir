package com.developersbreach.bassnoir.feature.compatibility

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.developersbreach.bassnoir.production.domain.PlaybackStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class CompatibilityViewModel(
    store: PlaybackStore,
) : ViewModel() {

    val state = store.state
        .map { it.toCompatibilityState() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, store.state.value.toCompatibilityState())
}
