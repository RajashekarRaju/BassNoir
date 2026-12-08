package com.developersbreach.bassnoir.feature.onboarding.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.developersbreach.bassnoir.feature.onboarding.OnboardingEvent
import com.developersbreach.bassnoir.feature.onboarding.OnboardingStep
import com.developersbreach.bassnoir.feature.onboarding.OnboardingViewModel

@Composable
fun OnboardingRoute(
    viewModel: OnboardingViewModel,
    back: () -> Unit,
    next: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    OnboardingScreen(state = state, back = back) {
        if (state.step == OnboardingStep.Ready) {
            viewModel.onEvent(OnboardingEvent.Complete)
        } else {
            next()
        }
    }
}
