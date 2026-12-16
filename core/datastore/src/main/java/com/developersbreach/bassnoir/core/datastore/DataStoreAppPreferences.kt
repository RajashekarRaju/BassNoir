package com.developersbreach.bassnoir.core.datastore

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

internal object PreferenceKeys {

    val PreferredDepth = intPreferencesKey("preferred_depth")
    val Onboarding = booleanPreferencesKey("onboarding_complete")
    val RememberDepth = booleanPreferencesKey("remember_depth")
    val RememberRequest = booleanPreferencesKey("remember_request")
    val RememberedRequest = booleanPreferencesKey("remembered_request")
    val NotificationRequested = booleanPreferencesKey("notification_requested")
    val NotificationDenial = booleanPreferencesKey("notification_denial_observed")
    val ShowDepth = booleanPreferencesKey("show_depth_in_status")
}

internal class DataStoreAppPreferences(
    private val store: DataStore<Preferences>,
    private val report: (PreferenceFailure) -> Unit,
) : AppPreferencesRepository {

    private fun Preferences.snapshot(): AppPreferences {
        val depth = this[PreferenceKeys.PreferredDepth]
        if (depth != null && depth !in 0..100) {
            throw CorruptionException("Invalid depth")
        }
        return AppPreferences(
            onboardingComplete = this[PreferenceKeys.Onboarding] ?: false,
            rememberDepth = this[PreferenceKeys.RememberDepth] ?: true,
            rememberRequest = this[PreferenceKeys.RememberRequest] ?: true,
            rememberedRequest = this[PreferenceKeys.RememberedRequest] ?: false,
            showDepthInStatus = this[PreferenceKeys.ShowDepth] ?: true,
            notificationRequested = this[PreferenceKeys.NotificationRequested] ?: false,
            notificationDenialObserved = this[PreferenceKeys.NotificationDenial] ?: false,
        )
    }

    override val appPreferences: Flow<AppPreferenceRead> = store.data
        .map<Preferences, AppPreferenceRead> {
            AppPreferenceRead.Available(value = it.snapshot())
        }.catch { cause ->
            val failure = when (cause) {
                is CorruptionException, is ClassCastException -> PreferenceFailure.Corruption
                is IOException -> PreferenceFailure.Read
                else -> throw cause
            }
            report(failure)
            emit(AppPreferenceRead.Failed(failure = failure))
        }

    override suspend fun update(
        update: PreferenceUpdate,
    ): PreferenceFailure? {
        return try {
            store.edit { values ->
                // Validate the existing typed values before any mutation; never reset corrupt storage.
                values.snapshot()
                when (update) {
                    PreferenceUpdate.CompleteOnboarding -> {
                        values[PreferenceKeys.Onboarding] = true
                    }

                    is PreferenceUpdate.NotificationRequestHistory -> {
                        values[PreferenceKeys.NotificationRequested] = true
                        values[PreferenceKeys.NotificationDenial] = update.denialObserved
                    }

                    is PreferenceUpdate.RememberDepth -> {
                        values[PreferenceKeys.RememberDepth] = update.enabled
                        if (update.enabled && update.preferredDepth != null) {
                            require(update.preferredDepth in 0..100)
                            values[PreferenceKeys.PreferredDepth] = update.preferredDepth
                        }
                    }

                    is PreferenceUpdate.RememberRequest -> {
                        values[PreferenceKeys.RememberRequest] = update.enabled
                        if (!update.enabled) values[PreferenceKeys.RememberedRequest] = false
                    }

                    is PreferenceUpdate.RememberedRequest -> {
                        if (values[PreferenceKeys.RememberRequest] != false) {
                            values[PreferenceKeys.RememberedRequest] = update.requested
                        }
                    }

                    is PreferenceUpdate.ShowDepthInStatus -> {
                        values[PreferenceKeys.ShowDepth] = update.enabled
                    }
                }
            }
            null
        } catch (_: CorruptionException) {
            PreferenceFailure.Corruption.also(report)
        } catch (_: ClassCastException) {
            PreferenceFailure.Corruption.also(report)
        } catch (_: IOException) {
            PreferenceFailure.Write.also(report)
        }
    }
}
