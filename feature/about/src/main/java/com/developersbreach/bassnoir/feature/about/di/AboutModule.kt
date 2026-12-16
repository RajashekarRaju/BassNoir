package com.developersbreach.bassnoir.feature.about.di

import com.developersbreach.bassnoir.feature.about.AboutViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

fun aboutModule(): Module {
    return module {
        viewModel {
            AboutViewModel(metadata = get())
        }
    }
}
