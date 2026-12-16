package com.developersbreach.bassnoir.feature.compatibility

import com.developersbreach.bassnoir.core.navigation.NoirRoute

sealed interface CompatibilityEvent {
    data class Navigate(
        val destination: NoirRoute,
    ) : CompatibilityEvent
}
