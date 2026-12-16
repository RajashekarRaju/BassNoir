package com.developersbreach.bassnoir.feature.home.di

import com.developersbreach.bassnoir.feature.home.HomeViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

fun homeModule(): Module {
    return module {
        viewModel {
            HomeViewModel(store = get())
        }
    }
}
