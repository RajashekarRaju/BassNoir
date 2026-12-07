package com.developersbreach.bassnoir.feature.settings.di

import com.developersbreach.bassnoir.feature.settings.SettingsViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

fun settingsModule() = module { viewModel { SettingsViewModel(get(), get()) } }
