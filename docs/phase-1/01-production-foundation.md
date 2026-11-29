# Phase 1.1 · Production application foundation

## Design and repository audit

- The v2 handoff is the product baseline. The three approved Home anchors are
  `home_active`, `home_off`, and `home_route_bt_speaker` in
  [the state index](../../design/state-index.json). The 62-state atlas, original string reference,
  SVGs, token JSON, browser prototype, and Kotlin geometry references cover Home, controls,
  onboarding, support, and illustrative Android system surfaces.
- The original image establishes the fine violet-to-copper ribbon. The approved Home replaces its
  focus frame and header subtitle with an edge-to-edge ribbon and one effect-state label. The
  approved PNGs also contain a short hero action hint. Phase 1.1 follows the written single-label
  direction and exposes the action and checked request state to accessibility services.
- The atlas and prototype show sample device names and fixed screenshot coordinates. Native Home
  uses available window space, actual safe insets, scrollable content and system-owned bars.
  No font ships with the handoff. Use Android's system sans and explicit weight, size and spacing.
- The browser preview's blocked copy assumes Android rejected a live effect. The Phase 1.1
  production adapter reports that a validated backend is unavailable. Home starts Dormant, and
  Signal Path shows Output unknown until a platform route adapter is integrated.
- Supporting screens are proposed v2 concepts. Settings and About are added to the menu when
  their destinations are implemented. Phase 1.1 Service status is a small state readout. Final
  support copy, notification settings when no service exists, preference restoration policy,
  app icon artwork, motion profiling, contrast and native screenshot baselines need review.

## Architecture and policy review

Before Phase 1.1, `MainActivity` inherited `FeasibilityActivity`. Probe code built the local audio
controller and owned the diagnostic visualizer and permission lifecycle. External discovery,
fixture capture, Spotify and ownership/provenance were already guarded by debug source sets and
experimental authorization. The app uses namespace/application ID
`com.developersbreach.bassnoir`, min SDK 31, and compile/target SDK 37.

The production dependency direction is `MainActivity / BassNoirApplication → production`.
Within `production`, `ui` reads the domain store and dispatches user intents, and `backend`
implements the domain port. The application composition root owns the single process store.
The navigation host uses a saveable destination and Android Back for the two implemented
destinations. Future storage/platform adapters can stay at this boundary when they have a caller.
The app module and shared research source layout are retained. Some legacy probe classes remain
in the release DEX under the existing package-scoped optimizer. The release manifest exposes
only the production entry, and the production graph has no dependency on the probe classes. Directly wiring the probe through the port would expose behavior whose
ownership and release guarantees remain unresolved.

The reducer keeps user request, requested Depth, availability, attachment, native control,
native enablement, depth capability/readback, expected route, and failure independently. A
generation scopes all processing observations to the current request. The backend owns native
resource cancellation and cleanup, including completion of superseded commands. The stock
runtime explicitly binds an unavailable backend in both variants. The simulated adapter and
named Compose previews live under `src/debug` and preview/test hosts supply them explicitly.
Request and Depth survive activity recreation in the process. Disk preferences, permission and
service lifecycle state are added when those features are wired.

The release manifest drops both probe audio permissions. Debug retains them and its existing
projection declaration. Notification permission and foreground-service eligibility are distinct.
A production service, notification channel, tile and background starts await a validated
capability and platform design. Expected media route integration can use the public media
attributes API on API 33+ when wired. Earlier releases and absent evidence can show Unknown.
See [service types](https://developer.android.com/develop/background-work/services/fgs/service-types),
[notification permission](https://developer.android.com/develop/ui/compose/notifications/notification-permission)
and [AudioManager](https://developer.android.com/reference/android/media/AudioManager).

The production audio gate remains closed. Session ownership and consent are unresolved.
Controlled research found a same-minimum-priority constructor could alter existing state and a
failed constructor could leave a live native handle. External applicability, lifecycle and
cleanup, quiet physical headroom characterization and adaptive DSP remain open.
See [ownership validation](../phase-0.7/shared-effect-ownership-validation.md),
[headroom verification](../phase-0.7/headroom-verification.md), and
[production attachment feasibility](../phase-0.7/production-attachment-feasibility.md).

## Review sequence

| Slice | Delivery | Review checkpoint |
| --- | --- | --- |
| 1.1 | Application shell, Home anchors, service-status readout, theme and preview backend, debug lab entry | Both variants build, reducer evidence tests, UI flow and lab smoke test, release manifest inspection |
| Home polish | Settle anchor spacing, motion and Depth gesture details, capture native screenshot baselines | Exact state IDs, reduced motion, RTL, compact/landscape and large text, TalkBack |
| Onboarding | Welcome → Compatibility → Permissions → Ready, add preference storage | First run stays Dormant, back stack and process recreation, skip/grant/deny when permission applies |
| Supporting screens | Settings → Notifications and Quick Settings setup, Audio compatibility, Service status, About | Status consistency, actionable settings links and focus, accessible text reflow |
| Native integration | Public expected output route, native permission interactions, eligible status notification and tile | OS behavior by API/OEM, notification/tile share the process store, disabled capabilities remain truthful |
| Validated backend | Independently reviewed audio adapter, if approved | Ownership, eligibility, native readback, interruption, cleanup, legal lifecycle and device matrix |

The diagnostic lab remains available as **Bass Noir Diagnostics** in the debug launcher, or
through `adb shell am start -W -n com.developersbreach.bassnoir/.feasibility.ui.FeasibilityActivity`.
The existing start/stop controls and authorization rules still apply.

## Verification

- Built the app debug, optimized release, and debug instrumentation APKs and the fixture debug APK.
  App debug/release and fixture debug lint reported zero errors.
- Passed 74 app JVM tests, six fixture JVM tests, and 18 host diagnostic tests.
- Passed five Compose tests on API 34 and API 36, including the three named Home scenarios,
  real unavailable behavior and state restoration, and the separate lab launch.
- Passed five existing non-playback engine, session observer, and provenance checks on API 34.
  The physical audio and ownership experiments were left at their archived research checkpoints.
- Verified a locally test-signed release APK on API 36. Home rendered Dormant with Output unknown
  and changed to Unavailable on request. Release inspection found just the production launcher,
  with no preview backend, diagnostic activity, Spotify attachment, projection service, or probe
  audio permissions.
- The initial release smoke test uncovered a startup access error from R8 moving a Kotlin
  collections facade outside its package. The release keep rule disables repackaging while
  retaining the existing optimization scope. The rebuilt APK passed the smoke test.
  See [R8 global options](https://developer.android.com/topic/performance/app-optimization/global-options).
