package com.developersbreach.bassnoir.production.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.developersbreach.bassnoir.core.datastore.AppPreferenceRead
import com.developersbreach.bassnoir.core.datastore.AppPreferencesRepository
import com.developersbreach.bassnoir.core.datastore.PreferenceFailure
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal data class LaunchState(
    val loaded: Boolean = false,
    val complete: Boolean = false,
    val failure: PreferenceFailure? = null,
)

internal class LaunchViewModel(
    private val repository: AppPreferencesRepository,
) : ViewModel() {

    private val mutableState = MutableStateFlow(LaunchState())
    val state = mutableState.asStateFlow()
    private var observation: Job? = null

    init {
        retry()
    }

    fun retry() {
        observation?.cancel()
        observation = viewModelScope.launch {
            repository.appPreferences.collect { read ->
                mutableState.value = when (read) {
                    is AppPreferenceRead.Available -> {
                        LaunchState(loaded = true, complete = read.value.onboardingComplete)
                    }

                    is AppPreferenceRead.Failed -> {
                        state.value.copy(failure = read.failure)
                    }
                }
            }
        }
    }
}
