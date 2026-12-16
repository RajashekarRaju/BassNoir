package com.developersbreach.bassnoir.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.developersbreach.bassnoir.core.ui.UiText
import com.developersbreach.bassnoir.production.domain.PlaybackIntent
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.PlaybackStore
import com.developersbreach.bassnoir.production.domain.RequestRecovery
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn

class HomeViewModel(
    private val store: PlaybackStore,
) : ViewModel() {

    private val effectChannel = Channel<HomeEffect>(Channel.BUFFERED)
    internal val effects = effectChannel.receiveAsFlow()
    private var awaitingMonitoring = false

    private val monitoringAccess = MutableStateFlow<Boolean?>(null)
    private val monitoringFailure = MutableStateFlow<UiText?>(null)

    internal val state = combine(store.state, monitoringAccess, monitoringFailure) { playback, granted, failure ->
        playback.toHomeState().copy(
            failure = failure ?: playback.toHomeState().failure,
            monitoringNotice = if (playback.monitoringPermissionRequired && granted == false) {
                UiText.Resource(id = R.string.home_monitoring_explanation)
            } else {
                null
            },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, store.state.value.toHomeState())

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

            HomeEvent.OpenSettings, HomeEvent.OpenMonitoringSettings -> Unit
        }
    }

    internal fun activate(
        monitoringGranted: Boolean,
    ) {
        val current = store.state.value
        if (current.monitoringPermissionRequired && !monitoringGranted &&
            current.request == PlaybackRequest.Dormant &&
            current.requestRecovery == RequestRecovery.CanRequest
        ) {
            if (!awaitingMonitoring) {
                monitoringFailure.value = null
                awaitingMonitoring = true
                effectChannel.trySend(HomeEffect.RequestMonitoringPermission)
            }
        } else {
            onEvent(event = HomeEvent.ToggleRequest)
        }
    }

    internal fun monitoringResult(
        granted: Boolean,
    ) {
        monitoringSnapshot(granted = granted)
        val pending = awaitingMonitoring
        awaitingMonitoring = false
        if (pending && granted && store.state.value.request == PlaybackRequest.Dormant &&
            store.state.value.requestRecovery == RequestRecovery.CanRequest
        ) {
            onEvent(event = HomeEvent.ToggleRequest)
        }
    }

    internal fun monitoringLaunchFailed() {
        awaitingMonitoring = false
        monitoringFailure.value = UiText.Resource(id = R.string.home_monitoring_launch_failed)
    }

    internal fun monitoringSnapshot(
        granted: Boolean,
    ) {
        monitoringAccess.value = granted
        if (granted) monitoringFailure.value = null
    }
}
