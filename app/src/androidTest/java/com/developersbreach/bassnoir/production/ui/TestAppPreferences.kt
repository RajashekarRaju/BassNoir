package com.developersbreach.bassnoir.production.ui

import com.developersbreach.bassnoir.core.datastore.AppPreferenceRead
import com.developersbreach.bassnoir.core.datastore.AppPreferences
import com.developersbreach.bassnoir.core.datastore.AppPreferencesRepository
import com.developersbreach.bassnoir.core.datastore.PreferenceFailure
import com.developersbreach.bassnoir.core.datastore.PreferenceUpdate
import kotlinx.coroutines.flow.MutableStateFlow

internal class TestAppPreferences(
    complete: Boolean = true,
) : AppPreferencesRepository {

    val snapshots = MutableStateFlow<AppPreferenceRead>(
        AppPreferenceRead.Available(value = AppPreferences(onboardingComplete = complete)),
    )
    override val appPreferences = snapshots

    override suspend fun update(
        update: PreferenceUpdate,
    ): PreferenceFailure? {
        val current = (snapshots.value as? AppPreferenceRead.Available)?.value ?: return PreferenceFailure.Read
        snapshots.value = AppPreferenceRead.Available(
            value = when (update) {
                PreferenceUpdate.CompleteOnboarding -> current.copy(onboardingComplete = true)

                is PreferenceUpdate.RememberDepth -> current.copy(rememberDepth = update.enabled)

                is PreferenceUpdate.RememberRequest -> current.copy(rememberRequest = update.enabled)

                is PreferenceUpdate.RememberedRequest -> current.copy(rememberedRequest = update.requested)

                is PreferenceUpdate.NotificationRequestHistory -> current.copy(
                    notificationRequested = true,
                    notificationDenialObserved = update.denialObserved,
                )

                is PreferenceUpdate.ShowDepthInStatus -> current.copy(showDepthInStatus = update.enabled)
            },
        )
        return null
    }
}
