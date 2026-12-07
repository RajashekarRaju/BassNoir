# Phase 1.3–1.6 application implementation and review

Implementation started on 29 November 2026 from `894558b` on `ui`, following the accepted
Phase 1.2.2 implementation `8ecd405` and verification `4386d4a`.

## Review status

The application destinations, preference flows and supported native adapters are implemented.
Production external enhancement remains unavailable. This is an application review candidate,
not a claim of completed physical-device, accessibility or audio validation. The outstanding
human/device checks below remain acceptance work; do not describe this record as release approval.

- [Exact 62-state inventory](03-completion-checklist.md).
- [Native destination captures and visual review references](application-review/README.md).
- Historical [Home performance/visual review](02-home-refinement.md) and
  [accepted architecture finalization](02-architecture-finalization.md).

## Implemented product inventory

| Experience | Implemented behavior |
| --- | --- |
| Welcome, compatibility introduction, permission explanation, Ready | Four destination scopes; Back/forward; static Canvas ribbon and resource copy; setup saves before Home; no unnecessary permission prompt |
| Home, Living Strings, Depth, Signal Path | Accepted renderer and geometry retained; restore-safe requests, gesture-end persistence and actual expected-output observation |
| Overflow | Settings, Service Status, About; native Back dismisses menu and destination stack |
| Settings | Remember Depth/request, confirmed persistence, inert last-request display, explicitly disabled automation; links to all supporting destinations |
| Notifications | Actual Android notification access, lifecycle reconciliation, system settings, persistent optional Depth content; live presentation remains backend-gated |
| Quick Settings | Real system add-tile flow, callback outcomes/manual fallback, native service, shared process state and unavailable appearance |
| Audio compatibility | Current availability and expected output; no app scanning or fabricated supported-app list; Service Status link |
| Service Status | Request/Depth/availability, attachment, native control/enablement, expected route and explicit cleanup/recovery axes |
| About | Actual package version, truthful build-specific privacy/support information, upstream acknowledgments and readable bundled licenses |

There are no invented support URLs, email addresses, app allowlists, device selectors or effect claims.
Native notifications, permission dialogs, tile rendering and settings remain Android-owned.

## Architecture and ownership

The 15 modules are app, five core modules, eight features and the independent session fixture.
`gradle/module-boundaries.json` is the full permitted edge catalog; resolved Gradle verification
checks the actual graph. Features import core contracts and never sibling features or app.

```mermaid
flowchart TD
    App --> Home
    App --> ServiceStatus
    App --> Onboarding
    App --> Settings
    App --> Notifications
    App --> QuickSettings
    App --> Compatibility
    App --> About
    App --> Audio
    App --> DataStore
    App --> Navigation
    App --> DesignSystem
    Home & ServiceStatus & Settings & Notifications & Compatibility & Onboarding --> Audio
    Settings & Notifications & Onboarding --> DataStore
    Audio --> DataStore
    Home & Onboarding & Settings & Notifications & QuickSettings & Compatibility & About --> Navigation
    Home & ServiceStatus & Onboarding & Settings & Notifications & QuickSettings & Compatibility & About --> UI
    Home & ServiceStatus & Onboarding & Settings & Notifications & QuickSettings & Compatibility & About --> DesignSystem
    UI --> Audio
```

App initializes an application-owned isolated Koin context; every owner supplies fresh definitions
from its `di` package. One process coroutine scope owns one PlaybackStore and unavailable backend.
One DataStore backing file supplies both typed repository views. App also owns actual package
metadata, LaunchViewModel and the expected-output observer. Destination factories resolve via
retained ViewModelStore owners. The four onboarding routes parameterize separate instances of
the same cohesive OnboardingViewModel. Back clears departed scopes; Home survives supporting visits.
Tests replace both preferences contracts in isolated graphs and close those graphs.
Android receiver/service entry points alone resolve the process store; renderers have no locator.
Pure utility mappers/builders are not unnecessarily injected.

Each feature has root State/Event/StateMapper/ViewModel files, module-owned DI and a screen route
collecting immutable StateFlow with lifecycle awareness. Events are sealed. No unused Effect
contracts exist: native operations use synchronous host callbacks plus durable result state.
Critical persistence outcomes are observed from the confirmed repository rather than navigation effects.

## Foundation corrections

An explicit Depth choice wins over delayed restoration even when it equals temporary 65.
Requests made before a successful first read are coalesced in state and withheld from the backend;
a successful retry restores/retains Depth before dispatching the final queued request.
Failed reads preserve pending intent and edits. Corruption cannot authorize reset or edits.

The serialized conflated writer coalesces intermediate changes over 120 ms; the final slider event
flushes without that delay. An interrupted process can still lose an edit that has not committed.
Independent request-memory failures cannot be erased by a successful Depth write. Audio evidence,
current-generation release safeguards and the existing no-op unsafe Retry policy are retained.

## Preferences and restoration

| Preference | Default | Owner / policy |
| --- | --- | --- |
| Onboarding complete | false | AppPreferencesRepository; only Ready commits true; navigation changes after success |
| Preferred Depth | 65 | DepthPreferencesRepository; integer 0–100; debounced/final-flushed while remembering enabled |
| Remember Depth | true | AppPreferencesRepository; off preserves old disk value, suppresses writes and restores 65 next process; enabling atomically saves live Depth |
| Remember request | true | AppPreferencesRepository; off clears inert remembered value |
| Remembered request | false | Process store writes preference only; settings displays it; never replayed as an activation |
| Show Depth in status | true | AppPreferencesRepository; real content preference for the gated native notification builder |

Keys are centralized, writes are atomic, independent concurrent edits do not replace snapshots.
Every app edit validates existing typed values; invalid Depth or mismatched key types preserve
storage. Corruption has no automatic replacement handler. Read IO can be retried by re-observation;
write IO retains the last confirmed values with a persistent explanation. Cancellation propagates.
Settings waits for confirmation; toggles do not falsely show a failed write as saved.
No effect handles, sessions, ownership authorization or processing evidence are persisted.

Launch waits for readable preferences, avoiding false first-run onboarding after storage failure.
The typed saveable stack validates restored names/root/transitions. Successful setup replaces the
entire onboarding stack with Home. Returning launches remain Dormant, including when request memory
is true. Native Details and tile preferences construct predictable Home-rooted stacks and consume
intents once so they can be opened repeatedly without replaying after recreation.

## Native functionality and capability gates

**Notification:** native low-importance channel and localized Notification.Builder presentation,
Details and generation/process-bound immutable revoke PendingIntents are implemented and tested
without posting. The non-exported receiver validates action, process token and generation, then
uses the same domain intent. No runtime live notification or audio processing foreground service
exists while the backend is withheld. POST_NOTIFICATIONS is intentionally not declared/requested:
there is no current live service feature needing it. Native app notification settings opens and its
actual access state is rechecked on resume. The atlas prompt/granted/legacy examples are not custom
Compose dialogs or fabricated permission outcomes. No decorative visibility toggle is added; Android
owns visibility/channel controls, as the accepted product decisions specify.

**Tile:** exported only behind BIND_QUICK_SETTINGS_TILE. API 33+ add requests use the real Android
callback; older supported versions offer manual edit guidance. State, subtitle, icon and description
come from current shared evidence. Only fully confirmed enhancement maps Active; unavailable backend,
unsupported capability and uncertain/failed cleanup map Unavailable. Background clicks never enable
attachment; cancellation passes through the store. Listening jobs stop with tile listening/destruction;
process recreation starts a fresh Dormant store. Long press resolves the native tile-preferences action.
The emulator's real add dialog completed, callback reported Added, the component appeared in
`sysui_qs_tiles`, and System UI bound the service with state 0 (Unavailable), without an FGS.

**Expected output:** API 33+ AudioManager media attributes query; passive device and MediaRouter
callbacks, activity reference-counted registration and cleanup. API 31–32, failures or empty outputs
show Unknown. Multiple reported devices show Multiple. Device type classifies phone, wired, USB and
Bluetooth, including the platform's explicit BLE speaker category; A2DP/BLE product names do not prove headphones/earbuds/speaker subtype, so generic Bluetooth
is used when subtype cannot be established. Connected-device lists are never substituted for routing.
No scan, connect, location, microphone or capture permissions were added. This observation cannot
prove another application's actual route, eligible session or applied enhancement.

API references checked against official documentation:
[expected media devices](https://developer.android.com/reference/android/media/AudioManager#getAudioDevicesForAttributes(android.media.AudioAttributes)),
[add-tile request](https://developer.android.com/reference/android/app/StatusBarManager#requestAddTileService(android.content.ComponentName,java.lang.CharSequence,android.graphics.drawable.Icon,java.util.concurrent.Executor,java.util.function.Consumer)),
[notification permission](https://developer.android.com/develop/ui/views/notifications/notification-permission).

## Error and recovery matrix

| Operation / failure | Durable presentation and recovery |
| --- | --- |
| First storage read IO | Launch holds its gate; explicit reread; no false fresh-install state |
| Depth initial read IO | Domain Failed initialization; edits and queued request retained; explicit retry before backend command |
| Depth/request-memory write IO | Independent Home notices; preserve live request/Depth; retry current value safely |
| Corrupt or invalid preferences | Preserve file/valid values, localized non-reset explanation; block unsafe edits/retry |
| Setup completion write | Remain Ready; no completion until commit; retry IO; no automatic corruption recovery |
| Settings/notification content write | Last confirmed values retained; durable explanation and reread before editing |
| System settings action unavailable/security failure | Durable NotificationsState explanation, Back remains available |
| Tile request denied/dismissed/error/unsupported | Actual typed outcome, explicit retry or manual guidance; no assumed installation |
| Route query/listener failure | Typed diagnostic reason; honest Unknown; safe re-observation on subsequent lifecycle |
| Stale native notification action | Ignore previous-process/wrong-generation intent; never restart or bypass cleanup |
| Audio unavailable / lost control / cleanup pending or failed | Existing domain result and safe cancellation; no unproved Retry or Dormant cleanup claim |
| Invalid restored route | Validate and fall back to permitted root/stack; never grant audio authority |

Unexpected programming errors and coroutine cancellation are not disguised as successful recovery.
No raw exception strings or stack traces are shown to users. Existing guarded technical diagnostics
remain separate from ordinary product copy.

## Design, localization and deliberate differences

Home Living Strings/Depth/Signal Path rendering was retained. Added shared Noir pinned support header,
scrolling layout, setting rows/switches, information rows and cached static ribbon. SVG-derived icons
join the owning design system. Onboarding/support use real text and Canvas paths, never screen bitmaps.
The permission ribbon uses the dormant palette. Settings remains mostly art-free; About uses short art.

Authored titles, labels, errors, actions, notification/tile/accessibility copy use prefixed Android
resources. Dynamic device names and actual version are external metadata. Locale percent formatting
is retained. No placeholder translations. Actual upstream license text is non-translatable and split
below Android's resource string limit. Notices were retrieved from Koin 4.1.1 LICENSE, Kotlin 2.2.10
LICENSE.txt, kotlinx.coroutines 1.9.0 LICENSE.txt and AndroidX's Apache LICENSE.txt; source URLs are
included in the displayed notices. This is bundled attribution, not a new project licensing claim.

Differences from older atlas copy are intentional: no optimistic external enhancement promises,
verified-app lists, audio/notification permission prompts without a supported feature, automatic start,
or artificial active native surface. Notification visibility stays with Android. Support is explicitly
unconfigured rather than an invented destination. Service Status adds useful native/cleanup axes.
Native system layout/OEM styling is not reproduced with custom UI. These differences require product
review before release alongside the native captures and visual references.

## Automated enforcement and verification

The generic scanner discovers features and multiple ViewModel contracts, requires root named files,
sealed events, root mappers and owning DI; checks core-only feature edges, cycles, DataStore ownership,
selected resource copy call sites, Material ownership and debug references. Fixture tests cover new
feature discovery, multiple destinations, missing contracts and forbidden imports. Resolved Gradle
edges and actual APK checks complement source heuristics. Human review remains necessary for semantic
DI scope correctness, complete copy detection, recoverability, listener lifecycle and visual fidelity.

Final checks use offline dependencies and `--max-workers=2` with only the app instrumentation APK.
An initial attempt to assemble every library test APK exhausted the configured 2 GiB daemon heap;
the bounded app-targeted command passed. A too-large combined license resource was split, removing
Android string-pool truncation. These corrected failures are not counted as successful runs.

## Accessibility, motion and performance

Existing Home semantics tests cover compact/standard/wide/landscape/large-font layouts, route names,
RTL range touch/keyboard behavior, fixed Depth, haptics and cleanup/error states. Added support-screen
checks cover 320 dp / 2× text / RTL and short landscape-style constraints, forward controls, scroll
reachability and pinned Back. The full destination flow catches controls that scroll offscreen;
the support header was corrected to keep Back visible.

Static token contrast against the lighter center background: normal text 15.72:1, muted text 8.11:1,
quiet text 5.26:1, violet 7.78:1 and warning 9.90:1. These calculations do not certify every composited,
focused or disabled control. Actual spoken TalkBack, full-period Living Strings observation, hardware
keyboard traversal of every supporting screen, three-button navigation and physical-device review
remain pending. Automated semantics are not reported as spoken accessibility approval.

The reduced-motion profile passed with Android animator duration scale set to 0: zero settled frames,
zero composition changes and 32,864 process bytes allocated in its sample. The emulator setting was
restored to 1. Earlier attempts passed only the profile argument without setting Android's duration
scale; those were invalid reduced-motion trials and were terminated/repeated.

The standalone motion attempt on SwiftShader recorded 58/58 deadline misses in steady drift
(draw p95 1.00 ms; total p95 274.84 ms; 163,936 allocated bytes; zero composition changes) and
30/30 during dragging (draw p95 5.54 ms; total p95 334.18 ms; 835,584 bytes; 27 composition changes).
Its full-range assertion failed at Depth 86, so the motion/background profile is **incomplete**.
An earlier run concurrent with a build also failed background idle; it is not a controlled comparison.
No optimization or improvement is inferred from these software-rendered timing samples.

Phase 1.2.2's physical Pixel sample recorded Depth draw p95 6.60 ms, total p95 46.29 ms and 2/128
misses. This run cannot be compared as equivalent hardware. Known Depth-drag deadline misses remain
open for a repeatable Pixel 6a investigation; accepted geometry/rendering optimizations were preserved.
Preference coalescing/final-flush behavior is covered by focused writer tests. Screen-transition and
startup timing claims require device context; no physical startup/allocation regression claim is made.

## Remaining acceptance work

- Physical Pixel 6a verification; no physical device was connected in this session.
- Spoken TalkBack and full-period Living Strings review by a human observer.
- Complete physical responsive/system-navigation/keyboard and OEM native-surface review.
- Comparable Home/Depth/transition/startup hardware performance measurements; unresolved drag misses.
- Multi-version device matrix (API 31/32 fallback, 33+ native permission/tile/route variants).
- Android 17 Espresso incompatibility remains the previously documented test infrastructure issue;
  this session used Android 16. Emulator coverage does not replace Pixel coverage.
- Live notifications, permission prompting, confirmed active tiles and verified external eligibility
  remain intentionally backend-gated; future audio authorization needs separate architecture review.

The diagnostic laboratory, DSP profiles, private evidence and ownership safeguards were preserved.
No physical playback, external effect attachment, headroom/ownership research or public release occurred.

## Git history

No commits were created, overriding the earlier milestone-commit request as instructed in the final
user constraint. Relevant existing history: `894558b` accepted-baseline record; `4386d4a` Phase 1.2.2
verification; `8ecd405` Koin/DataStore finalization; `526508b` Phase 1.2.1 verification; `7da4a35`
modularization. Review the Phase 1.3–1.6 changes against the approved baseline at `894558b`.


## Final build and test results

| Check | Result |
| --- | --- |
| Architecture source checks | Pass; generalized feature discovery and contract checks |
| Python host suites | 21 tests pass |
| All JVM/fixture debug unit tests | 112 tests, zero failures/errors |
| Resolved project edges | Pass |
| App lint debug/release | Zero errors; 25 / 23 warnings |
| Debug and optimized R8 release builds | Pass |
| App instrumentation APK | Pass |
| Android 16 selected full suite | 16 tests pass, including Koin, Home semantics/previews, flow, native actions and debug diagnostic launcher |
| Final visual/refinement regression subset | Six tests pass; final SVG-corrected flow, responsive support layouts, native actions, recreated MainActivity and diagnostic launcher |
| Final immutable navigation/native restoration recheck | Two tests pass |
| Static atlas capture | One opt-in capture test passed; 32 named fixture PNGs |
| Reduced-motion settled rendering | One opt-in profile passes at Android animation scale 0 |
| Motion/Depth/background profile | Incomplete/failed full-range assertion on SwiftShader; detailed above |
| Packaged debug/release boundaries | Pass, including AtlasFixtures exclusion from release |
| Compiled license resource pool | Both APKs contain no STRING_TOO_LARGE truncation marker |
| Actual optimized-release first/returning launch and process restoration | Pass with genuine DataStore; locally debug-signed test copy only |
| Real native tile/settings and request memory | Add/AlreadyAdded callbacks, bound Unavailable tile, long press, system settings return and inert request after cold process launch verified |

Lint warnings include pinned dependency upgrade suggestions, an incompatible upstream lifecycle lint
registry (its two checks are skipped), existing unused template resources and redundant manifest label;
debug additionally includes existing diagnostic API warnings. No dependency/SDK upgrade was made to
silence those warnings. The new mutable-collection state and inlined-device-type warnings were resolved;
the latter documents safe compile-time constants without invoking newer APIs on older devices.
Lifecycle correctness is also exercised by direct tests; lint alone cannot certify it.

Optimized release was locally signed with the existing debug test key solely for installation on the
disposable emulator. No release signing configuration, production key, upload or publication changed.
Only this disposable instance's app data was reset for genuine first-launch verification; no physical
device or user installation was modified. During compatibility onboarding, Android killed the background
process and a different process restored the same destination and Back behavior. Setup then persisted,
and another cold launch opened Dormant Home without repeating onboarding.

Single emulator `am start -W` observations: release fresh launch 346 ms, restored task 247 ms, returning
cold launch 380 ms; debug samples 719–966 ms, with a final restored debug launch 851 ms. These are shell
first-display timings, not a controlled benchmark, fully-drawn measurement, or hardware startup claim.
Real native request memory was independently verified before resetting test data: a requested but
unavailable state was persisted, then a cold process displayed Dormant while Settings retained the
inert requested preference. No audio effects were constructed.

[Verification logs](application-review/verification/) preserve the passing flow/native/release checks
and the incomplete profile separately. Build summary and lint/test counts are recorded there.
[Native captures](application-review/native/) include unavailable Home/tile, Android settings and the
optimized-release Dormant launch. Review all deliberate visual/copy differences before merging.

Final native recheck used the short approved Unavailable subtitle; Android reported state 0 and
`Bass Noir: Unavailable` as the full content description. The final optimized-release smoke also
opened and displayed bundled Apache license notices, and the normal debug build was restored.
The final two-test production/native smoke passed after the last route-mapper change. Public
TYPE_BLE_SPEAKER is classified as speaker from explicit platform evidence; generic A2DP device
names never supply that classification. The mapper regression covers both cases.

The disposable read-only emulator was closed after verification; the existing AVD disk state was not
persistently changed. Final optimized-release first-display smoke: 298 ms (single emulator observation,
not a benchmark). No physical device was connected. Source changes and review artifacts remain local.

## Consolidated preview follow-up

The extra [preview gallery](preview-gallery/README.md) collects all existing application design states
and laboratory preview variants in one debug-only Studio source file and a searchable rendered page.
All 54 central entries rendered successfully on Android 16. Catalogue checks match every Studio
wrapper to its approved state ID and viewport; browser checks decoded all 54 images and verified
filtering. Existing feature previews remain available. No production destination, audio permission,
DataStore instance or native effect was added. Release APK checks exclude the gallery classes.

Feature-local Studio preview correction: Studio logged a missing `ComposeViewAdapter`; feature
modules declared only the preview annotation artifact, while the renderer existed only in app.
All eight feature modules now declare debug-only `ui-tooling`. The new
`verifyPreviewRuntimeClasspaths` check failed before the fix and passes for all nine preview owners
afterward, including release exclusion. Debug/release builds, resolved project edges, architecture
and the 54-entry catalogue check pass. The design-system blueprint now requires standalone owner
classpath verification; the previous app-hosted native test could not detect this gap. Studio must
sync Gradle and refresh the debug preview; the editor's post-fix layoutlib render has not been driven
remotely.
