# DataStore blueprint

`core:datastore` owns the AndroidX Preferences DataStore factory and one process instance
for `datastore/bass_noir.preferences_pb`. The module keeps keys and format details private.
The contract offers typed snapshots and save failures.

```kotlin
interface DepthPreferencesRepository {
    val preferences: Flow<PreferenceRead>
    suspend fun save(value: DepthPreferences): PreferenceFailure?
}
```

Use an atomic `edit` for the preference update. Every value is constrained to 0–100.
The audio store reads the first snapshot on startup. A user edit already applied to
the live store wins over that asynchronous read. Restore changes only the preference,
without issuing a playback command. A serialized, debounced writer coalesces slider events
and stays process-owned through navigation. Process termination during the debounce or
write can omit the most recent edit.

```kotlin
single<DataStore<Preferences>> {
    val context = get<Context>()
    PreferenceDataStoreFactory.create {
        context.filesDir.resolve("datastore/bass_noir.preferences_pb")
    }
}
```

Do not open a second instance for the same backing file. Unit tests use a unique temp file,
close the scope before reopening it, and supply fake DataStore for failure and cancellation.
App graph tests replace the repository when isolated. Corruption is not reset automatically.
No native handles, session identifiers, request activation or authorization are persisted.
