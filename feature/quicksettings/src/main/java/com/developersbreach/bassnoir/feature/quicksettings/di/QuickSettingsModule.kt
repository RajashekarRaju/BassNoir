package com.developersbreach.bassnoir.feature.quicksettings.di

import com.developersbreach.bassnoir.feature.quicksettings.QuickSettingsViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

fun quicksettingsModule(): Module {
    return module { viewModel { QuickSettingsViewModel() } }
}
