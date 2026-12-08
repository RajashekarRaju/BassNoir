package com.developersbreach.bassnoir.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.developersbreach.bassnoir.core.datastore.AppPreferencesRepository
import com.developersbreach.bassnoir.core.datastore.PreferenceUpdate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class OnboardingViewModel(
    private val repository: AppPreferencesRepository,
    step: OnboardingStep,
) : ViewModel() {

    private val mutableState = MutableStateFlow(OnboardingState(step = step))
    val state = mutableState.asStateFlow()

    fun onEvent(
        event: OnboardingEvent,
    ) {
        when (event) {
            OnboardingEvent.Complete -> {
                if (state.value.step == OnboardingStep.Ready && state.value.canRetry &&
                    !state.value.saving &&
                    !state.value.completed
                ) {
                    mutableState.value = state.value.copy(saving = true)
                    viewModelScope.launch {
                        mutableState.value =
                            state.value.afterCompletion(repository.update(PreferenceUpdate.CompleteOnboarding))
                    }
                }
            }
        }
    }
}
