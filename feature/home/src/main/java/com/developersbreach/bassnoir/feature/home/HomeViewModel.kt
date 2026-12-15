package com.developersbreach.bassnoir.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.developersbreach.bassnoir.production.domain.PlaybackIntent
import com.developersbreach.bassnoir.production.domain.PlaybackStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class HomeViewModel(
    private val store: PlaybackStore,
) : ViewModel() {

    internal val state = store.state
        .map { it.toHomeState() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, store.state.value.toHomeState())

    internal fun onEvent(
        event: HomeEvent,
    ) {
        when (event) {
            HomeEvent.FinishDepth -> store.dispatch(PlaybackIntent.FinishDepth)

            HomeEvent.RetryPreferences -> store.dispatch(PlaybackIntent.RetryPreferences)

            HomeEvent.ToggleRequest -> store.dispatch(
                if (store.state.value.canVerifyCleanup) PlaybackIntent.VerifyCleanup else PlaybackIntent.Toggle,
            )

            is HomeEvent.ChangeDepth -> store.dispatch(PlaybackIntent.SetDepth(depth = event.percent))

            HomeEvent.OpenSettings -> Unit
        }
    }
}
