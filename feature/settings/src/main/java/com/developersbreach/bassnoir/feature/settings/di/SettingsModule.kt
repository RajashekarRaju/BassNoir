package com.developersbreach.bassnoir.feature.settings.di

import com.developersbreach.bassnoir.feature.settings.SettingsViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

fun settingsModule(): Module {
    return module {
        viewModel {
            SettingsViewModel(repository = get(), store = get())
        }
    }
}
