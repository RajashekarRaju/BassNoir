package com.developersbreach.bassnoir.core.datastore

import kotlinx.coroutines.flow.Flow

data class AppPreferences(
    val onboardingComplete: Boolean = false,
    val rememberDepth: Boolean = true,
    val rememberRequest: Boolean = true,
    val rememberedRequest: Boolean = false,
    val showDepthInStatus: Boolean = true,
    val notificationRequested: Boolean = false,
    val notificationDenialObserved: Boolean = false,
)

sealed interface AppPreferenceRead {
    data class Available(
        val value: AppPreferences,
    ) : AppPreferenceRead

    data class Failed(
        val failure: PreferenceFailure,
    ) : AppPreferenceRead
}

sealed interface PreferenceUpdate {
    data object CompleteOnboarding : PreferenceUpdate

    /** History only; Android remains authoritative for grants and current notification availability. */
    data class NotificationRequestHistory(
        val denialObserved: Boolean,
    ) : PreferenceUpdate

    data class RememberDepth(
        val enabled: Boolean,
        val preferredDepth: Int? = null,
    ) : PreferenceUpdate

    data class RememberRequest(
        val enabled: Boolean,
    ) : PreferenceUpdate

    data class RememberedRequest(
        val requested: Boolean,
    ) : PreferenceUpdate

    data class ShowDepthInStatus(
        val enabled: Boolean,
    ) : PreferenceUpdate
}

interface AppPreferencesRepository {
    val appPreferences: Flow<AppPreferenceRead>

    suspend fun update(
        update: PreferenceUpdate,
    ): PreferenceFailure?
}
