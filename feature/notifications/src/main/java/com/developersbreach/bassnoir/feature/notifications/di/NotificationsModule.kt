package com.developersbreach.bassnoir.feature.notifications.di

import com.developersbreach.bassnoir.feature.notifications.NotificationsViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

fun notificationsModule(): Module {
    return module {
        viewModel {
            NotificationsViewModel(repository = get(), delivery = get())
        }
    }
}
