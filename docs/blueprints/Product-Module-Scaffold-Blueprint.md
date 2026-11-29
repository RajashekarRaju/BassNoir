# Product module scaffold blueprint

Status: Proposed

## Use When

Adding a feature, reusable core capability, app entry point or build convention; moving existing
production code into modules.

## Good Existing Examples

Current `production.domain/PlaybackStore.kt` and `PlaybackBackend.kt` (Phase 1.1), and Phase 1.2's
generation-aware release status. These are starting points, not already modularized references. Home
and Service status become the reference features after review.

## Expected Files And Module Placement

```text
app/                           # MainActivity, root graph, DI, platform entrypoints
build-logic/                   # included build for Gradle conventions (if justified)
gradle/libs.versions.toml       # dependency catalog
core/
  audio/                       # PlaybackStore, domain, backend interface, reducer
  navigation/                  # typed route contracts and parsing/policy helpers
  designsystem/                # theme, tokens, semantic components, icons
  ui/                          # shared UiText, notice contract if needed
  preferences/                 # persistence contract/implementation (Phase 1.3)
feature/
  home/
  servicestatus/
  onboarding/                  # four cohesive destinations (Phase 1.3)
  settings/                    # Phase 1.4; other destinations get modules as built
  notifications/
  quicksettings/
  compatibility/
  about/
diagnostics/                   # proposed debug-only Android library, migrate safely
```

Only create modules needed now; do not scaffold empty Gradle modules. Keep audio types in core/audio
rather than a generic model bucket until reuse requires a split. Keep the unavailable concrete
backend and preview/test implementations wired by app variant. Prefer same existing package root
with owner-specific namespaces; preserve application ID, component identity where needed, and
instrumentation/fixture behavior. Each Android feature is an Android library with its own namespace,
resources and test source sets. Prefer Kotlin-only modules for platform-independent code where
existing dependencies permit.

## Ownership Boundaries

- `app` depends on feature implementations and relevant core modules; owns root graph and concrete
  wiring. Features depend on necessary core modules, never app or sibling features.
  `core:navigation` does not depend on feature implementations; graph assembly remains in app to
  avoid cycles. `core:designsystem` has no playback, navigation or feature dependencies.
  `core:audio` has no Compose or resource dependency. `core:ui` may own generic presentation
  helpers, not audio policy. Diagnostics are not a production audio backend.
- Use `implementation` by default; `api` only for types intentionally exposed in a public boundary.
  Convert current `internal` declarations to public only when crossing a real boundary. Keep
  reducers, platform adapters and component implementation internal where possible.
- Do not split API/implementation for every module or introduce use cases that only forward calls.
  No generic base ViewModel, global event bus or mega utilities module.

## State/Data Flow

App creates one application-scoped store and unavailable backend; screen routes obtain
destination-scoped ViewModels; ViewModels observe the store and dispatch typed intents. The store
serializes audio requests and authoritative updates. Screen-specific state is mapped, not copied
into a second mutable audio store. Future notification and tile use the same store/domain interface,
not HomeViewModel.

## Mapper Placement

Audio platform evidence mapping belongs in audio adapters; presentation mapping in feature
`mapper/`; navigation mapping in core/navigation. No Android resource IDs in audio domain.

## DI Ownership

Use constructor injection and app-owned composition root. Example target (illustrative, not a new
requirement for a DI framework):

```kotlin
class AppGraph(val playbackStore: PlaybackStore) {
    fun homeViewModel() = HomeViewModel(playbackStore)
    fun serviceStatusViewModel() = ServiceStatusViewModel(playbackStore)
}
```

ViewModel providers/factories must scope instances to back-stack entries; do not call these
constructors on every recomposition. Reuse the existing app-owned scope. Evaluate existing DI
configuration before proposing Hilt/Koin; do not add a framework by default. Bind debug preview
backend only in preview/test hosts, never regular debug runtime. Move diagnostic dependencies to
debug-only configurations when safe.

## Error Handling

Domain failures typed at the owning boundary; features own error copy and recovery affordances.
Startup or dependency failure must not simulate success. Keep failed release uncertain and block
unsafe retries. See Error Handling Blueprint.

## Tests

Module compilation, public contract/reducer tests, VM tests, app graph wiring, one store identity
across features, debug diagnostics/fixture smoke and optimized-release launch. Test resource merging
and variant exclusion, not just Kotlin compile. Preserve existing instrumentation commands and
private archive paths.

## Verification

Audit Gradle, AGP, Kotlin, Compose, min/target SDK, dependency graph, R8 rules, manifest merges and
package references first. Reuse existing versions; do not bundle dependency upgrades. Configure
shared Android/Compose/test settings via convention plugins only when they remove repetition; no
placeholder modules. Enable lint and existing static analysis across all modules; propose
formatting/Detekt or equivalent consistently after compatibility check. Inspect release APK/DEX and
manifest for diagnostics and preview code/permissions. Record actual commands, variant tasks,
results and limitations.

## Anti-Patterns

Sibling feature dependency; feature imports app; screen-owned backend; separate store per VM;
reverse dependencies; generic model dumping ground; moving debug code into main for convenience;
changing package/application identity incidentally; mass reformat of research sources.

## Related Guards

Proposed: module dependency allowlist/cycle check; variant dependency/manifest checks; lint resource
checks; build-convention coverage; architecture and release artifact verification. Add only after
confirming repository tooling.
