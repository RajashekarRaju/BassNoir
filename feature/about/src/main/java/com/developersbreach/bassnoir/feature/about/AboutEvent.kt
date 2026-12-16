package com.developersbreach.bassnoir.feature.about

import com.developersbreach.bassnoir.core.navigation.NoirRoute

sealed interface AboutEvent {
    data class Navigate(
        val destination: NoirRoute,
    ) : AboutEvent
}
