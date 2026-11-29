# ViewModel state blueprint

Status: Reviewed for Phase 1.2.1. See the phase record for verification and open work.

## Current lifecycle and state

Both feature ViewModels map the same injected PlaybackStore into an immutable StateFlow in
`viewModelScope`. They keep the small presentation mapping current for the destination owner
lifetime. Routes collect with `collectAsStateWithLifecycle`. Motion runs in drawing code and
its resume gate is provided by the activity, independent of store observation. The two
features use typed events and direct host navigation callbacks. They need no effect flow.

## Use When

Adding a screen ViewModel, state derivation, user event, asynchronous operation or UI effect.

## Good Existing Examples

The existing Phase 1.1 `PlaybackStore` reducer and Phase 1.2 `releaseRequested`/`Releasing`
correction provide the audio-domain baseline. Home and Service status ViewModels are proposed
reference implementations, not existing classes.

## Expected Files And Module Placement

Each destination owns `viewmodel/*ViewModel.kt`, `contract/*State.kt`, `contract/*Event.kt`,
`contract/*Effect.kt` (if meaningful), `mapper/*StateMapper.kt`, and focused `model/` classes where
needed. Tests mirror these packages. Use immutable data classes for independent fields and sealed
interfaces for mutually exclusive modes and typed inputs. Do not force a sealed
loading/success/error wrapper around a screen that can display content and a failure simultaneously.

## Ownership Boundaries

ViewModel owns business-facing presentation decisions and coordination, not native audio handles,
Compose, `Activity`, navigation controllers, or localized Android resource lookup. Store owns
serialized domain updates and generation checks; features never mutate evidence. UI owns transient
animation, focus, gesture and layout mechanics. Use `SavedStateHandle` for restorable screen
arguments only, not authoritative audio evidence. Persist preferences through the preference owner
in Phase 1.3. Initial launch remains Dormant.

## State/Data Flow

Use lifecycle-aware `StateFlow` collection in routes. Keep mutable flows private; prefer derived
flows over copying state into another mutable store. Example target contracts (imports and resource
declarations omitted; integrate against actual code):

```kotlin
sealed interface HomeEvent {
    data object ToggleEnhancement : HomeEvent
    data class DepthChanged(val depth: Int) : HomeEvent
    data object OpenServiceStatus : HomeEvent
}

data class HomeState(
    val hero: HeroUiModel,
    val depth: DepthUiModel,
    val signalPath: SignalPathUiModel,
    val notice: NoticeUiModel?,
)

class HomeViewModel(private val store: PlaybackStore) : ViewModel() {
    val state: StateFlow<HomeState> = store.state
        .map(::mapHomeState)
        .stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000),
            mapHomeState(store.state.value)
        )

    @MainThread
    fun onEvent(event: HomeEvent) {
        when (event) {
            HomeEvent.ToggleEnhancement -> store.dispatch(PlaybackIntent.Toggle)
            is HomeEvent.DepthChanged -> store.dispatch(PlaybackIntent.SetDepth(event.depth))
            HomeEvent.OpenServiceStatus -> Unit // route handles direct navigation
        }
    }
}
```

Prefer splitting navigation callbacks out of the event handler if direct host navigation is the only
use. Example for a screen that actually requires effects:

```kotlin
sealed interface ServiceStatusEffect {
    data object OpenSystemSettings : ServiceStatusEffect
    data class ShowTransientNotice(val message: UiText) : ServiceStatusEffect
}
```

These are optional, noncritical host requests, not the current Service status requirements. Do not
create effects simply to satisfy a folder convention. A user tap can invoke a route callback
immediately. If a business-dependent outcome must survive backgrounding or recreation, model it as
state with an operation ID and acknowledgement. A route handles it only while lifecycle-active and
acknowledges after handling; make handling idempotent and revalidate after recreation. Do not
promise exactly-once delivery across process death. For best-effort effects, document dropped/replay
behavior explicitly, use a single lifecycle-aware consumer, and never rely on them for permission
results, persistent error notices, or cleanup.

Use structured concurrency with `viewModelScope`, cancellable child work, injected dispatchers only
when needed. Never catch `CancellationException` as an error. Prevent duplicate operations with
state/serialization at the owning boundary; reject stale async responses using request identity. Do
not reset failure/evidence merely because a screen is recreated.

## Mapper Placement

`HomeStateMapper.kt` maps every `PlaybackStatus` (Dormant, Awakening, Awakened, Waiting,
Unavailable, Releasing, Interrupted), expected output and Depth capability into immutable UI models.
`ServiceStatusStateMapper.kt` maps fact rows, error details and permitted actions independently from
the same snapshot. Use exhaustive `when`; no default branch masking newly added states. Keep domain
truth in the reducer; do not reimplement it in mappers. For example, map `Releasing` to the
localized Turning off label and `ReleaseFailed` to an enduring critical notice. Map requested depth
and actual depth separately. `UiText.Resource` contains resource ID and formatting arguments,
resolved with current locale in UI. Feature mapper owns resource IDs.

## DI Ownership

App creates one process-owned store. Destination-scoped ViewModels receive that store via factories
or the established DI framework. No direct native constructors. Dispatcher and fake collaborators
are injectable at meaningful boundaries. No generic base ViewModel or service locator in leaf UI.

## Error Handling

Represent persistent faults and recovery eligibility in state. Availability is not necessarily an
exception. `DepthWriteFailed` must not masquerade as successfully applied depth; `ReleaseFailed`
remains Interrupted until confirmed resolution. No UI-driven auto retry, no unsafe reacquisition.
Error Handling Blueprint owns taxonomy and recovery rules; do not change audio-domain policy as part
of a mechanical migration.

## Tests

Use deterministic coroutine tests (`runTest`, controlled Main dispatcher) and a fake backend with
explicit evidence. Assert initial state, request/depth events, fixed depth, available/unavailable,
stale generation rejection, release confirmation and failure, depth failure, simultaneous
content/error, and no duplicate submissions across recreation. Test both features observe the same
store. Where using `WhileSubscribed`, start a collector in the test before expecting emissions. Test
optional effects according to their documented lifecycle semantics. Test cancellation is not
converted to failure.

## Verification

Focused VM/mapper/store tests, module compile, app debug and optimized release, lint, actual UI
check of each mapped status. Confirm no second store, no native calls from feature, no simulated
production evidence. Record existing policy gaps separately from refactor changes.

## Anti-Patterns

Mutable public flows; redundant audio state; universal loading/error wrapper; `remember` business
decisions; exception text in UI; bare fire-and-forget critical events; blocking main thread; generic
base ViewModel; updating StateFlow at animation-frame rate.

## Related Guards

Proposed: dependency and pure-screen import guards; exhaustive mapper tests; lifecycle collection
check. See UI Feature, Error Handling and Module Scaffold blueprints.
