package com.developersbreach.bassnoir.core.navigation.di

import com.developersbreach.bassnoir.core.navigation.DestinationModels
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

fun navigationModule() = module {
    viewModel { DestinationModels() }
}
