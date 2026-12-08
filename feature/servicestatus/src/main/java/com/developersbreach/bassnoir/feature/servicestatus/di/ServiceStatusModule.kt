package com.developersbreach.bassnoir.feature.servicestatus.di

import com.developersbreach.bassnoir.feature.servicestatus.ServiceStatusViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

fun serviceStatusModule(): Module {
    return module {
        viewModel {
            ServiceStatusViewModel(store = get())
        }
    }
}
