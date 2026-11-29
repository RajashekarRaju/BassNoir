# Phase 1.2.1 · Production architecture and modularization

## Checkout and baseline

The approved Home checkpoint is `acb2832`. The actual starting checkout was `59d7868` on
`ui`, which added the six blueprints and their index. The app still consisted of `:app`
and the debug-only `:session-fixture`. The app held the production store, both Compose screens,
a saveable Home/Service status enum, launch and diagnostic wiring, and all production resources.
Legacy engines, visualizers and part of the lab still compiled from `app/src/main`.
Discovery, guarded attachment, capture, provenance and the diagnostic activity lived in the
debug source set. Release contained an empty discovery stub and reachable production Home.

The baseline audit covered the version catalog, app and fixture build scripts, both manifests,
release R8 rules, source sets and dependency resolution. The app ID is
`com.developersbreach.bassnoir`, with min SDK 31 and compiled/target SDK 37.
The wrapper is Gradle 9.6.0 with JDK 25 for the daemon and Java 11 bytecode.
AGP is 9.5.2, the Kotlin Compose plugin is 2.2.10, and the Compose BOM is 2026.02.01.
The app resolved Compose UI 1.10.4, Material 3 1.4.0, Activity 1.8.2, Lifecycle 2.9.4,
and coroutines 1.9.0. Espresso stays at 3.5.1. Existing package-scoped R8 optimization and
the release `-dontrepackage` fix are retained. Primary anchors are the three Phase 1.2 Home
screenshots and their exact state IDs. Existing geometry and drawing are the renderer baseline.

Baseline debug, optimized release and instrumentation APKs built. The 78 app JVM tests,
6 fixture JVM tests and 18 host tests passed. App and fixture lint reported zero errors.
The connected Pixel 6a captured the three Home states and ran the existing opt-in frame sampler.

## Implemented dependency graph

```text
app ──▶ feature:home ───────────▶ core:audio, core:ui, core:designsystem, core:navigation
 │
 ├────▶ feature:servicestatus ──▶ core:audio, core:ui, core:designsystem
 └────▶ core:audio, core:designsystem, core:navigation

core:ui ──▶ core:audio
session-fixture (independent app; existing shared ownership-test source)
```

`core:ui` is justified by two live consumers of the shared labels, route names, failure
messages and resource resolution. The design system only knows component presentation.
The audio store and contracts have no Compose or Android framework dependency. The Android
library variant keeps the fake adapter in debug while using the existing AGP tooling.
The runtime unavailable adapter stays in app. Source and variant type are distinct.

```text
app/
  src/main/.../BassNoirApplication.kt, MainActivity.kt
  src/main/.../production/backend/UnavailablePlaybackBackend.kt
  src/main/.../production/ui/BassNoirApp.kt         # bindings, destination lifetimes, saveable host
  src/debug/.../audio, feasibility, ui/theme       # original probes, lab, legacy styling
  src/testDebug/.../audio, feasibility            # research regression tests
  src/androidTest/.../production/ui               # Compose, captures, device frame sampling
core/
  audio/src/main/.../production/domain/           # PlaybackState, PlaybackBackend, PlaybackStore
  audio/src/debug/.../production/backend/         # PreviewPlaybackBackend
  designsystem/src/main/.../core/designsystem/    # NoirTheme, NoirControls, NoirScreenSurface
  navigation/src/main/.../core/navigation/        # NoirRoute
  ui/src/main/.../core/ui/                         # UiText, PlaybackPresentation, common strings
feature/
  home/src/main/.../feature/home/                 # State/Event, StateMapper, ViewModel
    screen/                                      # HomeRoute, HomeScreen
    components/, rendering/                     # Depth, Signal Path, Living Strings geometry
  servicestatus/src/main/.../feature/servicestatus/
    screen/                                      # ServiceStatusRoute, ServiceStatusScreen
    ServiceStatusState.kt, ServiceStatusStateMapper.kt, ServiceStatusViewModel.kt
  {home,servicestatus}/src/{debug,test}/           # preview examples and feature JVM tests
scripts/check_architecture.py
```

Both routes receive destination ViewModels from the app's retained `DestinationModels`.
Home is the root and its ViewModel survives a visit to Service status. Back clears the popped
Service status scope. Activity recreation restores the saveable route and retains the
ViewModel stores. The process-owned PlaybackStore continues to serialize typed intents and
same-generation observations. Each ViewModel maps it to an immutable StateFlow in
`viewModelScope`. Routes collect while lifecycle-active and send navigation or business events.
Pure screens and artwork consume presentation models. Home's phase updates stay in drawing,
with the original resume and reduced-motion gates.

### Reviewed decisions and deviations

- **DI and navigation.** Manual constructor injection and existing AndroidX factories cover the
  current graph. `NoirRoute` owns the two route identities and their parent relationship. The app
  owns registration and Back. Hilt, Koin, Navigation Compose, a serializer, public deep links,
  onboarding and separate future modules would require distinct work and review.
- **Build conventions.** SDK and bytecode levels live in the version catalog. The Android library
  plugin resolves from the same AGP artifact as the app. Activity constraints align standalone
  Compose library graphs to the app's already-resolved 1.8.2. Lifecycle ViewModel and
  runtime-compose are explicitly declared at the existing resolved version where used.
  No dependency upgrades were bundled.
- **Diagnostics.** The former main audio and feasibility code was moved byte-for-byte into app
  debug. Research JVM tests moved with it. The empty release stub was removed. The debug
  manifests, qualified launcher and provider names, permissions, consent and ownership code,
  shared test source and Phase 0.7 archives were preserved. A standalone diagnostics module is
  deferred because the existing tests and app/fixture setup rely on these debug variant and
  component boundaries, which can be migrated separately.
- **Styling.** Both features consume shared theme, backdrop, target size, icon button and notice.
  Service status uses the shared primary button. Material Text consumes shared typography.
  The Home menu, custom Depth track and route glyphs stay with their only feature.
  No universal error or effect bus was needed. Resource values and Android formatting remain
  localizable. The preview and parity captures use fake evidence in debug hosts only.
- **Guards.** The Python check covers literal project dependencies, selected production Kotlin
  imports and duplicate main string names. It does not inspect qualified references, aliases,
  generated sources, resolved artifact metadata, translations or UI string literals. Use Gradle
  resolution, lint, APK inspection and source review for those boundaries.

## Errors and action eligibility

| Evidence or condition | Home | Service status | Production action |
| --- | --- | --- | --- |
| Availability Unknown / Available | Existing status from evidence | No availability notice | Ordinary request action where eligible |
| Availability Unavailable | Unavailable when requested | Explains the current build | Cancel the request |
| Availability Unsupported | Unavailable when requested | Explains the session limitation | Cancel the request |
| AttachFailed | Unavailable with accessible failure detail | Localized attachment failure | Cancel the request |
| ControlLost | Interrupted with accessible failure detail | Localized control-loss notice | Cancel the request |
| ServiceFailed | Interrupted with accessible failure detail | Localized processing interruption | Cancel the request |
| DepthWriteFailed | Requested setting remains visible with a warning | Requested and last reported applied Depth, or Unknown | No restart or optimistic applied value |
| Off requested, cleanup unconfirmed | Turning off; request unchecked | Same status, request shown separately | Await current-generation evidence |
| ReleaseFailed | Interrupted with accessible reason | Persistent cleanup failure | No restart from an off request |
| Detached and disabled, confirmed | Dormant | Shows the off request | Ordinary request action restored |

The reducer's evidence and generation logic is preserved. Its Retry intent still accepts any
on request, and the store itself does not certify restart safety or track last-good readback
across incomplete evidence reports. The old Service status presentation offered Retry based
on generic interruption/availability. The production features now withhold Retry, recheck
the Home action against current cleanup evidence, and recheck that Disable cannot toggle a
stale off request back on. Domain-policy work, verified native retry and attachment remain
separate approvals. The app runtime backend remains unavailable.

## Verification and review examples

- Use the three named methods of `HomeReviewCaptureTest` with `-e captureHome true`.
  Use the resulting app-private files at `files/home-review/<state-id>.png`. See
  `HomeRenderingProfileTest` for a native frame sampling example without audio.
- Copy the constructor-injected tests in the two feature modules and the cross-feature
  cleanup/Depth failure checks in `HomeRefinementTest`. `ProductionHomeTest` covers restoration
  and shared state across navigation.
- The existing Espresso runner cannot initialize on the Pixel's Android 17 build.
  Pixel measurements and native UI inspection are separate evidence. Use Android 16 for the
  Compose runner and test-signed optimized release launch. The release smoke install leaves
  the Pixel's research debug build permissions alone.

### Results

Implementation commit `7da4a35` follows the blueprint-only baseline `59d7868` and the
approved Home implementation `acb2832`. The follow-up evidence commit contains this record
and the three final captures.

- Built app debug, app optimized release, debug instrumentation and fixture debug. Debug
  and release lint across the applicable modules reported zero errors. The runtime dependency
  comparison retained the baseline Compose UI, Material, Activity, Lifecycle and coroutine
  versions.
- Passed 81 JVM tests across app (70), audio (5), Home (4), and Service status (2), plus
  6 fixture and 18 host tests. The app has no configured release JVM test task. Release was
  verified via its optimized build, artifact inspection and native launch.
- Android 16 passed 13 instrumentation checks. Eleven cover Home previews, touch/keyboard
  behavior, cross-feature failure presentation, recreation and the debug launcher. Two
  cover diagnostic component defaults and synthetic registration/delivery without playback.
- The Pixel 6a passed native production taps, accessibility node checks, navigation and
  the debug lab launch. Both before and after completed three screenshot cases. All three
  1080 × 2400 captures had zero changed pixels in the 1080 × 2210 app-content comparison
  starting at y=110, excluding Android status and navigation chrome. The Phase 1.2 captures
  remain in their original directory.
- Packaged debug permissions matched the baseline exactly. The test-signed optimized release
  presented Dormant on launch, Unavailable on request, and returned to Dormant from Service
  status. Release kept only the production launcher and declared no probe audio permissions.
  Sixteen sampled DEX markers for the preview backend, lab, native probe engines, observation,
  guarded attachment, capture and provenance were present in debug and absent from release.
  The baseline release had still included the Android probe implementation.

| Pixel capture | Final |
| --- | --- |
| `home_active` | [Pixel 6a screenshot](architecture-review/home_active.png) |
| `home_off` | [Pixel 6a screenshot](architecture-review/home_off.png) |
| `home_route_bt_speaker` | [Pixel 6a screenshot](architecture-review/home_route_bt_speaker.png) |

### Native frame sampling

Same Pixel 6a and debug host, one baseline run and two final runs. Frame duration values are
milliseconds. ART allocation and Compose changes are process-level observations.

| Window | Build | Frames | Draw p50 / p95 | Total p95 | Deadline misses | Applied Compose changes |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| Steady Awakened | Baseline | 241 | 1.63 / 1.98 | 30.33 | 0 | 0 |
| Steady Awakened | Final A | 241 | 1.59 / 1.97 | 30.21 | 0 | 0 |
| Steady Awakened | Final B | 240 | 1.69 / 2.16 | 30.26 | 0 | 0 |
| Depth drag | Baseline | 128 | 1.50 / 5.99 | 47.54 | 1 | 64 |
| Depth drag | Final A | 127 | 5.66 / 6.62 | 47.53 | 2 | 81 |
| Depth drag | Final B | 128 | 1.46 / 6.71 | 47.67 | 1 | 62 |

Both final runs submitted zero settled Home frames in the background. A separate system
animation-scale-zero run submitted zero steady frames, and the previous scale was restored.
Steady animation stayed near 60 frames per second. Depth draw p95 was higher in both final
samples. The median and applied changes varied between final runs, while total p95 was close
to baseline. The sample does not establish the cause. Depth drag performance remains open.

The Android 17 Espresso compatibility issue, full-period visual review and spoken TalkBack
review remain open. Production attachment and recovery still await a separate policy and
evidence review. This phase stops at architecture and visual review.
