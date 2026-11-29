# Navigation and deep-link blueprint

Status: Reviewed for Phase 1.2.1. See the phase record for verification and open work.

## Current route host

`core:navigation` owns the typed `NoirRoute` enum and the parent relationship for Home and Service
status. The app owns the saveable destination and feature registration. Its activity-retained
`DestinationModels` creates a ViewModel store for each route, retains it through activity
recreation, and clears Service status on pop. Home emits the typed Service status target.
The device and toolbar Back paths share the same pop operation. There are no deep links or
added exports in this milestone.

## Use When

Adding a destination, modifying Back or restoration behavior, handling external launch intents,
notification details, tile long press or system settings actions.

## Good Existing Examples

Use `NoirRoute.kt` and `BassNoirApp.kt` as the typed route and host examples.
`01-product.md` defines the intended future graph.

## Expected Files And Module Placement

```text
core/navigation/.../NoirRoute.kt
core/navigation/.../RouteResolver.kt       # only when external entry is introduced
core/navigation/.../RoutePolicy.kt         # when onboarding gate is introduced
app/.../navigation/NoirNavHost.kt          # registers feature adapters
feature/home/.../screen/HomeRoute.kt
feature/servicestatus/.../screen/ServiceStatusRoute.kt
```

Navigation contracts are centrally findable. App owns host assembly because the host must import
feature implementations and core modules must not. Feature routes do not import sibling feature
code. Use existing Compose navigation or a typed Jetpack Navigation implementation after dependency
audit; no forced migration to an unverified library version.

## Ownership Boundaries

Navigation owns route identity and validation, app owns back-stack and platform integration, feature
owns UI and screen events. No `NavController` in ViewModels or leaf components. Routes are not
authority to attach audio, grant permissions, or restore native handles. External entries must not
activate enhancement. Honor onboarding completion and Android Back semantics.

## State/Data Flow

Illustrative typed destination contract; use appropriate serialization annotations if the selected
host requires them:

```kotlin
sealed interface NoirRoute {
    data object Home : NoirRoute
    data object ServiceStatus : NoirRoute
    data object Welcome : NoirRoute
    data object OnboardingCompatibility : NoirRoute
    data object PermissionExplanation : NoirRoute
    data object Ready : NoirRoute
    data object Settings : NoirRoute
    data object NotificationSettings : NoirRoute
    data object QuickSettingsSetup : NoirRoute
    data object AudioCompatibility : NoirRoute
    data object About : NoirRoute
}
```

Implement only Home/ServiceStatus in 1.2.1; later route definitions are planned inventory, not
registered placeholders. HomeRoute emits a typed target, app host navigates. Onboarding completion
clears onboarding stack once persisted (Phase 1.3); return launches restore safe preferences, not
active processing. Back from Service status returns to originating screen when available. Direct
notification details and tile behavior are Phase 1.5; validate intent and defer through onboarding
when necessary. No public deep-link scheme or exported component added in 1.2.1.

## Mapper Placement

Route-to-host conversion and external intent parsing belong in navigation boundary; platform intent
opening belongs in app/platform adapter. If external entries are later required, allowlist supported
routes and parse full segments, reject malformed/unknown input and untrusted extras; route parsing
never substitutes for authorization. Do not encode session IDs or effect state into URLs.

## DI Ownership

App builds the host and provides destination-scoped ViewModel factories. Features receive typed
callbacks. Platform launchers are route/app-owned; ViewModels receive typed results, not Activity
references.

## Error Handling

Unknown route falls back to a safe allowed destination, with localized explanation if appropriate.
Unavailable external system action is handled at the platform boundary and mapped to a notice. Do
not treat permission denial or cancellation as success or require onboarding restart. Do not launch
an external activity repeatedly on recomposition. See Error Handling Blueprint for durable outcomes.

## Tests

Home to Service status and Back, repeated navigation, rotation, saved back stack, destination-scoped
VM, no native side effects on navigation. Future: onboarding gate/completion, malformed input and
unrecognized destination, notification details, absent system handlers and permission cancellation.
Verify no exported activation path.

## Verification

Navigation module tests and app host Compose checks, debug/release launch; compare baseline UI and
system insets. Record unavailable platform flows as deferred rather than passed.

## Anti-Patterns

Stringly typed routes scattered through UI, core graph importing feature implementations,
screen-owned NavController, unvalidated intents, replayed activation on restoration, adding
speculative deep links or permissions.

## Related Guards

The literal dependency check, APK manifest inspection and `ProductionHomeTest` cover different
parts of the current graph. Add external route validation tests when an external entry exists.
