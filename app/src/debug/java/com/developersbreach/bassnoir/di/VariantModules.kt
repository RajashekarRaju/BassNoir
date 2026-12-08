package com.developersbreach.bassnoir.di

import com.developersbreach.bassnoir.feasibility.di.diagnosticsModule
import org.koin.core.module.Module

internal fun variantModules(): List<Module> {
    return listOf(diagnosticsModule())
}
