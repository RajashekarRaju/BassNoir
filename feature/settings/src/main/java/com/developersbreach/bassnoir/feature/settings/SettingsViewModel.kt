package com.developersbreach.bassnoir.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.developersbreach.bassnoir.core.datastore.AppPreferencesRepository
import com.developersbreach.bassnoir.core.datastore.PreferenceUpdate
import com.developersbreach.bassnoir.production.domain.PlaybackStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val repository: AppPreferencesRepository,
    private val store: PlaybackStore,
) : ViewModel() {

    private val mutableState = MutableStateFlow(SettingsState())
    val state = mutableState.asStateFlow()
    private var observation: Job? = null

    init {
        observe()
    }

    private fun observe() {
        observation?.cancel()
        observation = viewModelScope.launch {
            repository.appPreferences.collect {
                mutableState.value = it.toSettingsState(state.value)
            }
        }
    }

    fun onEvent(
        event: SettingsEvent,
    ) {
        when (event) {
            SettingsEvent.Retry -> {
                if (state.value.canRetry) {
                    mutableState.value = state.value.copy(loading = true, readFailure = null, writeFailure = null)
                    observe()
                }
            }

            is SettingsEvent.Navigate -> {
                Unit
            }

            is SettingsEvent.Update -> {
                if (state.value.canEdit) {
                    mutableState.value = state.value.copy(saving = true)
                    viewModelScope.launch {
                        val update = when (val value = event.value) {
                            is PreferenceUpdate.RememberDepth -> {
                                value.copy(preferredDepth = store.state.value.requestedDepth)
                            }

                            else -> {
                                value
                            }
                        }
                        val failure = repository.update(update)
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
