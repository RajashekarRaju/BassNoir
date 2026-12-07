package com.developersbreach.bassnoir.feature.notifications.di

import com.developersbreach.bassnoir.feature.notifications.NotificationsViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

fun notificationsModule() = module { viewModel { NotificationsViewModel(get()) } }
