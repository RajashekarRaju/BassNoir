package com.developersbreach.bassnoir.feature.onboarding.di

import com.developersbreach.bassnoir.feature.onboarding.OnboardingStep
import com.developersbreach.bassnoir.feature.onboarding.OnboardingViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

fun onboardingModule(): Module {
    return module {
        viewModel { parameters ->
            OnboardingViewModel(repository = get(), step = parameters.get<OnboardingStep>())
        }
    }
}
