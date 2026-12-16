package com.developersbreach.bassnoir.core.datastore.di

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.developersbreach.bassnoir.core.datastore.AppPreferencesRepository
import com.developersbreach.bassnoir.core.datastore.DataStoreAppPreferences
import com.developersbreach.bassnoir.core.datastore.DataStoreDepthPreferences
import com.developersbreach.bassnoir.core.datastore.DepthPreferencesRepository
import org.koin.core.module.Module
import org.koin.dsl.module

fun dataStoreModule(): Module {
    return module {
        single<DataStore<Preferences>> {
            val context = get<Context>()
            PreferenceDataStoreFactory.create {
                context.filesDir.resolve("datastore/bass_noir.preferences_pb")
            }
        }
        single<AppPreferencesRepository> {
            DataStoreAppPreferences(store = get()) { failure ->
                Log.w("BassNoirPreferences", "event=storage_failure reason=${failure.name}")
            }
        }
        single<DepthPreferencesRepository> {
            DataStoreDepthPreferences(store = get()) { failure ->
                Log.w("BassNoirPreferences", "event=storage_failure reason=${failure.name}")
            }
        }
    }
}
