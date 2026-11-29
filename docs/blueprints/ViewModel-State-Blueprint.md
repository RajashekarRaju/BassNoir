# ViewModel state blueprint

State and Event are separately named Kotlin files. Export an immutable StateFlow derived
from the authoritative store. Changes to preference and playback evidence flow through that
store. The Home and Service Status ViewModels keep their small mapped states current while
their destination owns them. Routes observe through `collectAsStateWithLifecycle`.

```kotlin
// HomeEvent.kt
internal sealed interface HomeEvent {
    data object ToggleRequest : HomeEvent
    data class ChangeDepth(val percent: Int) : HomeEvent
    data object OpenServiceStatus : HomeEvent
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
state with an acknowledgement, rather than an ephemeral Effect. Current menu and Back
events navigate synchronously. No effect flow or Effect file is needed.

Test restoration, duplicate dispatch, stale generations, durable failure and cancellation.
Collect mapped flows with a controlled Main dispatcher in local tests.
