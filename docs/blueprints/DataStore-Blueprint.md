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

Use an atomic `edit` for the preference update. Depth is constrained to 0–100.
The audio store reads the first successful snapshot on startup; until then it coalesces user requests without submitting backend commands. A user edit already applied to
the live store wins over that asynchronous read. Restore changes only the preference,
without issuing a playback command. A serialized, debounced writer coalesces slider events
and stays process-owned through navigation. The final slider gesture event flushes the current value without the 120 ms debounce.
Process termination before an edit completes can still omit that edit; do not claim durable success early.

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
No native handles, session identifiers, live request activation or authorization are persisted.

`AppPreferencesRepository` exposes `Flow<AppPreferenceRead>` and atomic typed
`PreferenceUpdate` operations. Both repository views share the same DataStore; keys live in
`PreferenceKeys`. Defaults: onboarding incomplete; remembered Depth on (65); remembered request
on with its inert value off; status Depth text on. Disabling Depth persistence preserves the
stored value, suppresses Depth writes and restores 65 on next process start. Re-enabling it
atomically stores the current live Depth. Disabling request memory clears its inert value.

Launch waits for a readable snapshot, rather than treating a failure as a fresh install.
Ready marks completion only after a successful edit. Settings render confirmed snapshots,
retain values on failed writes and require a storage reread before another edit. Corruption,
invalid Depth and wrong key types preserve the file and block edits; no reset handler exists.
IO can be retried by resubscribing; cancellation and unexpected programmer errors propagate.
Startup explicit Depth edits win even when equal to the temporary default. Inert remembered
requests are never replayed into PlaybackStore. Isolated graphs replace **both** repository
contracts to avoid accidentally opening the process backing file twice.

Notification request history shares this store: requested-before and observed-denial flags only.
Persist the attempt before launching Android permission UI; a failed write prevents that request,
while skipping remains available. Never persist permission grants or infer audio authorization.
