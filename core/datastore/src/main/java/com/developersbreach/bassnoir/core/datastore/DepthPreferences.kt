package com.developersbreach.bassnoir.core.datastore

import kotlinx.coroutines.flow.Flow

data class DepthPreferences(
    val preferredDepth: Int = DefaultDepth,
) {

    init {
        require(preferredDepth in 0..100)
    }

    companion object {
        const val DefaultDepth = 65
    }
}

enum class PreferenceFailure {
    Read,
    Write,
    Corruption,
    ;

    // A corrupt file needs an explicit recovery policy before it can be replaced.
    val canRetryStorage: Boolean get() = this != Corruption
}

sealed interface PreferenceRead {
    data class Available(
        val preferences: DepthPreferences,
    ) : PreferenceRead

    data class Failed(
        val failure: PreferenceFailure,
    ) : PreferenceRead
}

interface DepthPreferencesRepository {
    val preferences: Flow<PreferenceRead>

    suspend fun save(
        value: DepthPreferences,
    ): PreferenceFailure?
}
