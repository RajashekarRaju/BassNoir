# Phase 1.2.2 · Architecture finalization

Baseline `526508b` on `ui`. Home parity and baseline render timings are recorded in the
[Phase 1.2.1 record](02-architecture-modularization.md). This milestone covers the two current
destinations and production infrastructure. The diagnostic lab remains a debug entry.

## Modules and dependency scopes

```text
:app
 ├─ :feature:home → :core:audio, :core:designsystem, :core:navigation, :core:ui
 ├─ :feature:servicestatus → :core:audio, :core:designsystem, :core:ui
 └─ :core:audio, :core:datastore, :core:designsystem, :core:navigation
:core:ui → :core:audio → :core:datastore
:session-fixture (independent research app)
```

Koin 4.1.1 is a published stable release built with Kotlin 2.1.21. It works with the
project's Kotlin 2.2.10 toolchain. AndroidX Preferences DataStore 1.1.7 is catalog-pinned.
The app uses the public Koin Compose ViewModel API, without a compiler plugin or new
navigation framework. Koin Compose brings Activity from 1.8.2 to the resolved 1.10.1.
Compose UI remains at 1.10.4, Material 3 at 1.4.0, and Lifecycle at 2.9.4.
[Koin compatibility table](https://insert-koin.io/docs/support/releases/)

The application composes fresh `AudioModule`, `DataStoreModule`, `NavigationModule`,
`HomeModule` and `ServiceStatusModule` definitions. App owns Android Context and the
binding to the unavailable backend. Koin allocates a singleton store, backend, repository,
and DataStore per production process. The injected audio scope runs on Main and is
cancelled if the graph closes. App exposes its graph through `KoinIsolatedContext` to
the host. Isolated test graphs can replace bindings without overriding the production graph.

The typed navigation policy and destination ViewModel owner are in `core:navigation`.
The app registers both routes and saves the current destination. An activity-owned
ViewModel retains the destination owners. Popping Service Status clears its owner.
Koin creates feature ViewModels against those explicit owners. The production hand-built
ViewModel providers are gone.

The debug variant adds `DiagnosticsModule`. It injects a diagnostic session factory
using typed activity inputs, including its existing lifecycle scope and expected-route
callback. Audio probe implementations, capture and consent, platform resources created
after authorization, and the independent fixture remain within their research lifetimes.
The release graph has no debug registrations.

## Feature and visual ownership

Each feature has a root ViewModel, independently named mapper, State file, Event file,
and module-owned `di` binding. Neither destination needs an Effect. Route adapters
collect immutable StateFlow with lifecycle awareness. Screens receive mapped state and
callbacks. Local scrolling, menu, focus and drawing state stays local.

Noir owns text roles, chrome and device icons, notices, buttons, menus, slider styling,
focus, haptics, backdrop and shared tokens. The feature retains distinctive Home
artwork, Depth track geometry and route layout. Dialogs have no current consumer.
Compose preview hosts continue to supply only simulated debug state. Shared playback
copy lives in `core:ui`. Screen and accessibility labels remain Android resources.
Depth uses the configuration locale's percent formatter and glyph.

## Persistence and safe recovery

The private `preferred_depth` key is the only persisted preference. The repository
exposes typed snapshots and writes atomically to `datastore/bass_noir.preferences_pb`.
The audio store restores the first snapshot without issuing an audio command or
overwriting an already applied edit. A 120 ms debounce and a single writer coalesce
slider changes. A very recent edit can be lost at abrupt process termination. IO
failures leave requested Depth intact and surface typed read/write notices. Corruption
blocks automatic overwrite. Storage logs contain typed reason codes and no raw exception.
Cancellation propagates. No processing, native details, or authorization are persisted.

Recovery policy lives in the one store. Duplicate explicit requests are idempotent.
Starting while cleanup is unconfirmed or failed is blocked for both Toggle and explicit
requests. Failed cleanup stays Interrupted across incomplete current-generation reports.
Stale reports are ignored. Restart becomes eligible only after detached and disabled
evidence without held control. A cancel action can still turn off an on request.
Retry sends no command, since this backend has no authorized recovery path. The backend
is still unavailable. Native attachment, control and enabled evidence remain separate
from user request and preferred Depth.

## Enforcement and blueprint inventory

- `scripts/check_architecture.py` checks named feature contracts, selected imports,
  module-owned Koin definitions, Material and AndroidX DataStore ownership, direct copy
  patterns and merged main resource names. It is a source scan, so aliases, custom
  formatting, generated Kotlin and arbitrary strings still need lint and review.
- `verifyResolvedProjectEdges` compares actual direct debug/release runtime project
  dependencies with `gradle/module-boundaries.json`.
- `scripts/check_release_boundaries.py` checks probe permissions and named diagnostic
  and simulation DEX markers. APK startup and the isolated graph test check runtime
  construction and replacement. The DEX check is scoped to the sampled markers.
- The [blueprint index](../blueprints/README.md) lists the six revised guides and the
  dedicated Koin and DataStore guides. The examples correspond to current files.

## Verification and remaining limits

Implementation commit `8ecd405` follows `526508b` on `ui`. The following evidence
commit contains the recorded results and native captures.

- Debug, optimized release, instrumentation and fixture APKs built. Per-module debug and
  release lint reported zero errors. The source and resolved-variant graph checks passed.
- Passed 87 JVM tests across the app and production modules, 6 fixture JVM tests, and
  18 host tests. Storage tests reopened a real temporary DataStore and covered typed
  IO failures, corruption and cancellation. Store tests verified startup/edit ordering,
  coalescing, durable failures, stale evidence and blocked retries.
- Android 16 passed 14 instrumentation checks. The suite checked process singleton
  identity, isolated graph overrides, destination ownership, all three Home previews,
  gestures and focus, shared errors, Activity recreation, the diagnostics launcher and two
  existing non-playback diagnostic checks. The Pixel's Android 17 Espresso
  incompatibility remains open.
- The Pixel 6a debug app persisted a changed Depth across process death and returned
  Dormant. Optimized release startup, navigation and persistence passed on Android 16.
  One initial smoke attempt encountered an emulator System UI stall prompt. Home had
  launched behind it, and the checks passed after dismissal. Release APK inspection
  passed the diagnostic/preview DEX checks and contained no probe audio permissions.
  Debug permission declarations matched baseline. The Pixel's original Depth and
  animation setting were restored.
- No audio playback, capture, or external attachment experiments were used for these
  checks.

### Visual parity

Pixel 6a comparison used the 1080 × 2210 RGB app content crop starting at y=110,
excluding the system chrome. Each comparison had **zero changed pixels**. Home
uses the checked-in Phase 1.2.1 anchors. Service Status uses a refreshed baseline
from the unmodified app before this refactor.

| State ID | Before | After |
| --- | --- | --- |
| `home_active` | [Baseline](architecture-review/home_active.png) | [Final](finalization-review/home_active.png) |
| `home_off` | [Baseline](architecture-review/home_off.png) | [Final](finalization-review/home_off.png) |
| `home_route_bt_speaker` | [Baseline](architecture-review/home_route_bt_speaker.png) | [Final](finalization-review/home_route_bt_speaker.png) |
| `status_blocked` | [Baseline](finalization-review/before/status_blocked.png) | [Final](finalization-review/status_blocked.png) |

### Frame sampling

Same Pixel 6a and debug host as the modularization record. Baseline values below
are its two final samples. Durations are milliseconds.

| Window | Phase 1.2.1 draw p95 | Phase 1.2.2 draw p95 | Final total p95 | Frames | Deadline misses |
| --- | ---: | ---: | ---: | ---: | ---: |
| Steady Awakened | 1.97–2.16 | 2.03 | 30.33 | 241 | 0 |
| Depth drag | 6.62–6.71 | 6.60 | 46.29 | 128 | 2 |

Steady motion caused zero recorded Compose changes. Home submitted zero settled frames
when backgrounded and at system animation scale zero. Draw p95 was comparable to the
Phase 1.2.1 samples. Depth deadline misses and variability remain open, and the sample
does not attribute changes to dependency injection. [Android FrameMetrics](https://developer.android.com/reference/android/view/FrameMetrics)

A full-period visual motion review and a spoken TalkBack walkthrough remain open.
External attachment and recovery still need separately approved backend evidence.

## Review decision

The user accepted the Phase 1.2.2 foundations on 2026-11-29. Implementation `8ecd405` and
verification `4386d4a` establish the approved baseline for subsequent feature screens. Use the
[blueprints](../blueprints/README.md) and the compiled Home and Service Status implementations
as references. The verification limits above remain open, and the production audio backend
remains unavailable.
