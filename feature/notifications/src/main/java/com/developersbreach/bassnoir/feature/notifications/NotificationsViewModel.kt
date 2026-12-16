package com.developersbreach.bassnoir.feature.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.developersbreach.bassnoir.core.datastore.AppPreferencesRepository
import com.developersbreach.bassnoir.core.ui.UiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class NotificationsViewModel(
    private val repository: AppPreferencesRepository,
    private val delivery: NotificationsDelivery,
) : ViewModel() {

    private val mutableState = MutableStateFlow(NotificationsState())
    val state = mutableState.asStateFlow()
    private var observation: Job? = null

    init {
        observe()
        viewModelScope.launch {
            delivery.state.collect { mutableState.value = state.value.copy(delivery = it) }
        }
    }

    private fun observe() {
        observation?.cancel()
        observation = viewModelScope.launch {
            repository.appPreferences.collect {
                mutableState.value = it.toNotificationsState(state.value)
            }
        }
    }

    fun onEvent(
        event: NotificationsEvent,
    ) {
        when (event) {
            NotificationsEvent.OpenSystemSettings -> { }

            is NotificationsEvent.SystemResult -> {
                mutableState.value = state.value.copy(
                    systemFailure = if (event.success) {
                        null
                    } else {
                        UiText.Resource(id = R.string.notifications_system_failed)
                    },
                )
            }

            NotificationsEvent.Retry -> {
                if (state.value.canRetry) {
                    mutableState.value = state.value.copy(loading = true, readFailure = null, writeFailure = null)
                    observe()
                    delivery.refresh()
                }
            }

            is NotificationsEvent.Navigate -> { }

            is NotificationsEvent.Update -> {
                if (state.value.canEdit) {
                    mutableState.value = state.value.copy(saving = true)
                    viewModelScope.launch {
                        val failure = repository.update(event.value)
                        mutableState.value = state.value.copy(
                            saving = false,
                            writeFailure = failure,
                        )
                    }
                }
            }
        }
    }
}
