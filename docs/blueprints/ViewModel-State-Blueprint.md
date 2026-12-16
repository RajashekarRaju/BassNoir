# ViewModel state blueprint

State and Event are separately named Kotlin files. Export an immutable StateFlow derived
from the authoritative store. Playback evidence flows through PlaybackStore; confirmed application preferences come from AppPreferencesRepository. Destination presentation state does not duplicate audio authority. The Home and Service Status ViewModels keep their small mapped states current while
their destination owns them. Routes observe through `collectAsStateWithLifecycle`.

```kotlin
// HomeEvent.kt
internal sealed interface HomeEvent {
    data object ToggleRequest : HomeEvent
    data class ChangeDepth(val percent: Int) : HomeEvent
    data object FinishDepth : HomeEvent
    data object RetryPreferences : HomeEvent
    data object OpenSettings : HomeEvent
}

// HomeViewModel.kt
internal val state = store.state.map { it.toHomeState() }
    .stateIn(viewModelScope, SharingStarted.Eagerly, store.state.value.toHomeState())
```

The independently named `HomeStateMapper.kt` maps domain evidence into presentation. For
example it derives `canToggle` from the store's `requestRecovery`. It does not decide when
audio may recover. State carries persistent failures across visits. User cancellation and
failed audio cleanup are distinct.

An Effect is only warranted for an implemented one-shot host action. Put such a contract
in `<Destination>Effect.kt`, for example `sealed interface ExampleEffect` with a typed
`OpenSystemSettings` case for a destination that actually opens system settings. Document
delivery lifetime and cancellation. A consequence that must survive recreation belongs in
state with an acknowledgement, rather than an ephemeral Effect. Current Settings and Back
events navigate synchronously. Onboarding uses a separately named Effect in acknowledged destination state for native permission
requests, settings and continuation. It is consumed before launch, and never persisted.

Test restoration, duplicate dispatch, stale generations, durable failure and cancellation.
Collect mapped flows with a controlled Main dispatcher in local tests.

Storage init state and queued requests are explicit PlaybackState fields. Depth write failure
and request-memory write failure are independent, so one successful write cannot hide another
failed preference. Onboarding owns durable saving/completed/failure state; launch independently
observes the confirmed completion. Tile-add success is only a platform callback outcome, never an
optimistic UI state. Notification permission is reconciled from Android on lifecycle changes. NotificationsViewModel
observes its module-owned NotificationsDelivery port for actual permission, dismissal and typed
delivery failure state. It never owns a second playback state or posts native notifications.
