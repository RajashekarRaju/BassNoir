package com.developersbreach.bassnoir.feature.onboarding.di

import com.developersbreach.bassnoir.feature.onboarding.OnboardingViewModel
import com.developersbreach.bassnoir.feature.onboarding.OnboardingStep
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

fun onboardingModule() = module { viewModel { parameters -> OnboardingViewModel(get(), parameters.get<OnboardingStep>()) } }
