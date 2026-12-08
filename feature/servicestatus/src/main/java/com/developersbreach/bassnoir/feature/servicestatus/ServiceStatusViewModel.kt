package com.developersbreach.bassnoir.feature.servicestatus

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.developersbreach.bassnoir.production.domain.PlaybackIntent
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.PlaybackStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class ServiceStatusViewModel(
    private val store: PlaybackStore,
) : ViewModel() {

    internal val state = store.state
        .map { it.toServiceStatus() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, store.state.value.toServiceStatus())

    internal fun onEvent(
        event: ServiceStatusEvent,
    ) {
        when (event) {
            ServiceStatusEvent.Back -> Unit

            ServiceStatusEvent.DisableRequest -> store.dispatch(
                PlaybackIntent.SetRequest(request = PlaybackRequest.Dormant),
            )
        }
    }
}
