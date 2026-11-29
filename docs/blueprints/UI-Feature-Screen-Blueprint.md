# UI feature screen blueprint

Status: Reviewed for Phase 1.2.1. See the phase record for verification and open work.

## Copy the implemented features

Each destination has one Route, Screen, ViewModel, State/Event source and StateMapper.
Pure screens accept domain-free presentation state. Components and rendering stay under the
feature when their design is unique. Debug previews call the pure Screen. The app instrumentation
suite proves navigation and cross-feature consistency. Share resources or styled controls when
there are real consumers. Use Material Text with design-system typography, and keep the
approved Home menu and custom slider in the Home feature.

## Use When

Adding or changing a Compose destination, route adapter or screen-owned reusable UI.

## Good Existing Examples

Phase 1.2 `HomeScreen`, `LivingStrings`, `DepthControl`, `SignalPath`, `RibbonGeometry` and
`ServiceStatusScreen`. Use the compiled route/screen separation and preserve approved visual baselines.

## Expected Files And Module Placement

```text
feature/home/src/main/kotlin/com/developersbreach/bassnoir/feature/home/
  screen/HomeRoute.kt
  screen/HomeScreen.kt
  viewmodel/HomeViewModel.kt
  contract/HomeState.kt
  contract/HomeEvent.kt
  contract/HomeEffect.kt         # only if meaningful effects exist
  mapper/HomeStateMapper.kt
  model/DepthUiModel.kt          # only when a distinct model is useful
  model/SignalPathUiModel.kt
  components/HomeHeader.kt
  components/HomeHero.kt
  components/DepthControl.kt
  components/SignalPath.kt
  rendering/LivingStrings.kt
  rendering/RibbonGeometry.kt
feature/home/src/main/res/values/strings.xml
feature/home/src/debug/.../HomePreviews.kt
feature/home/src/test/.../HomeViewModelTest.kt
feature/home/src/test/.../HomeStateMapperTest.kt
feature/home/src/androidTest/.../HomeScreenTest.kt
```

Service status mirrors this convention (`ServiceStatusRoute`, `ServiceStatusScreen`,
`ServiceStatusViewModel`, `ServiceStatusState`, `ServiceStatusEvent`, mapper and components as
needed). Group onboarding destinations within one module; each meaningful destination gets its own
route/screen/VM contract, shared flow progress lives in a graph-scoped state holder only if needed.
Avoid empty packages and micro-composables extracted solely to satisfy line counts.

## Ownership Boundaries

Route is the only screen-level place that acquires VM, lifecycle-collects state, invokes
navigation/permission launchers and hosts effects. Screen accepts immutable state and typed
callback; children accept narrow state/callbacks. No repository, store, DI or NavController in
screen/components. UI must not derive policy (retry eligibility, actual attachment, availability) or
map domain failures. UI can resolve resources, handle layouts/constraints, gestures, focus, scroll,
animation and Canvas drawing. Move nontrivial geometry math into `rendering`, not VM. Keep 42
strings, 196 points and existing lifecycle/reduced-motion optimization.

## DesignSystem Usage

Use semantic text, buttons, menus, rows, dialogs and status/error primitives from
`core:designsystem`. No repeated Material component styling, raw text imports or local fonts/colors
for common roles. Feature-specific Canvas or layout primitives are allowed; local artwork tokens
stay with owner and shared tokens come from approved design. See Design System Blueprint.

## State/Data Flow

```kotlin
@Composable
fun HomeRoute(viewModel: HomeViewModel, navigate: (NoirRoute) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HomeScreen(state = state, onEvent = { event ->
        when (event) {
            HomeEvent.OpenServiceStatus -> navigate(NoirRoute.ServiceStatus)
            else -> viewModel.onEvent(event)
        }
    })
}

@Composable
internal fun HomeScreen(state: HomeState, onEvent: (HomeEvent) -> Unit) {
    HomeContent(
        hero = state.hero,
        depth = state.depth,
        signalPath = state.signalPath,
        notice = state.notice,
        onToggle = { onEvent(HomeEvent.ToggleEnhancement) },
        onDepthChanged = { onEvent(HomeEvent.DepthChanged(it)) },
        onDetails = { onEvent(HomeEvent.OpenServiceStatus) },
    )
}
```

`HomeContent` represents the existing layout and uses narrow child inputs; illustrative signatures,
imports omitted. Route-level direct navigation is presentation behavior; business-dependent
navigation follows acknowledged state. Preview invokes `HomeScreen` directly with fixtures, no VM or
native audio. Preserve `home_active`, `home_off`, `home_route_bt_speaker` preview identifiers and
truthful runtime behavior.

## Mapper Placement

Map `PlaybackState` into `HomeState` / `ServiceStatusState` in feature mappers. Decide labels,
enabled reasons, status tones, retry eligibility and error affordances once; resource lookup stays
UI-local. No `Context` in VM; format localized percentages with current locale at presentation
boundary or injected formatter. Route name from system is data, not hardcoded copy. Stable list keys
when relevant.

## DI Ownership

Route receives destination-scoped VM from app factory/DI. Preview uses immutable sample state, not
production DI. Only dependencies required by feature declared in module.

## Error Handling

Render inline notices or error details independently of decorative content and route availability.
Preserve user state; don't obscure requested vs actual processing. A critical release failure
remains visible in Home and Service status. Retry is shown only when an explicitly approved recovery
policy permits it. Accessibility semantics announce meaningful changes, not animation frames.

## Tests

VM and mapper tests; pure screen previews for every status including Releasing and Interrupted,
unsupported route, fixed Depth, and unavailable production backend. Test gestures, disabled reasons,
live regions, keyboard/RTL, large text, contrast, reduced motion and state after recreation.
Screenshot parity for the three approved Home IDs and status screen; compare same
device/viewport/density/font/motion and note dynamic differences. Test layout, not merely semantics
assertions.

## Verification

Compile feature, run focused tests, debug and optimized release build, lint; preserve physical
baseline, record screenshot evidence and performance metrics with comparable method. Keep Phase 1.2
human TalkBack/full-loop checks and Depth drag limitation open unless performed. No
acoustic/attachment experiments.

## Anti-Patterns

ViewModel in leaf composable, `remember` business state, direct store dispatch in screen, raw route
strings, hardcoded user copy, duplicate Material styling, per-frame VM updates, backend access in
preview.

## Related Guards

`scripts/check_architecture.py` checks selected pure-screen imports. Visual parity is verified by
native captures, and resource usage separately by lint and review.
