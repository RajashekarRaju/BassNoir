package com.developersbreach.bassnoir.core.datastore

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

internal class DataStoreDepthPreferences(
    private val store: DataStore<Preferences>,
    private val report: (PreferenceFailure) -> Unit,
) : DepthPreferencesRepository {

    override val preferences: Flow<PreferenceRead> = store.data
        .map<Preferences, PreferenceRead> { values ->
            val depth = values[PreferenceKeys.PreferredDepth] ?: DepthPreferences.DefaultDepth
            if (depth in 0..100) {
                PreferenceRead.Available(
                    preferences = DepthPreferences(
                        preferredDepth = if (values[PreferenceKeys.RememberDepth] == false) {
                            DepthPreferences.DefaultDepth
                        } else {
                            depth
                        },
                    ),
                )
            } else {
                PreferenceRead.Failed(failure = PreferenceFailure.Corruption.also(report))
            }
        }.catch { cause ->
            val failure = when (cause) {
                is CorruptionException, is ClassCastException -> PreferenceFailure.Corruption
                is IOException -> PreferenceFailure.Read
                else -> throw cause
            }
            report(failure)
            emit(PreferenceRead.Failed(failure = failure))
        }

    override suspend fun save(
        value: DepthPreferences,
    ): PreferenceFailure? {
        return try {
            store.edit { values ->
                val previous = values[PreferenceKeys.PreferredDepth]
                if (previous != null && previous !in 0..100) {
                    throw CorruptionException("Invalid preferred depth")
                }
                if (values[PreferenceKeys.RememberDepth] != false) {
                    values[PreferenceKeys.PreferredDepth] = value.preferredDepth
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
