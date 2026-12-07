package com.developersbreach.bassnoir.feature.compatibility.di

import com.developersbreach.bassnoir.feature.compatibility.CompatibilityViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

fun compatibilityModule() = module { viewModel { CompatibilityViewModel(get()) } }
