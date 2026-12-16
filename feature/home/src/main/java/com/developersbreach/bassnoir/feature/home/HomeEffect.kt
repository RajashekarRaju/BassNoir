package com.developersbreach.bassnoir.feature.home

internal sealed interface HomeEffect {
    data object RequestMonitoringPermission : HomeEffect
}
