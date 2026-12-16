# Android development and verification

The app uses Kotlin and Jetpack Compose. Koin assembles the application graph, DataStore persists
supported preferences, and one audio store owns user requests and processing evidence. Module
boundaries and destination conventions are documented in
the [architecture blueprints](blueprints/README.md). Dependency and SDK versions live in
the [version catalog](../gradle/libs.versions.toml).

Current priorities, parked work and baseline acceptance results live in the
[central task tracker](TASKS.md). Update task status there; keep procedures here and dated evidence
in the linked review documents. Baseline acceptance means dependable development, not publication.

## Continuous integration

The single [CI workflow](../.github/workflows/ci.yml) runs on pushes, pull requests and manual
dispatch. It runs Python unit tests, repository/architecture/preview source checks, Kotlin style,
all configured local JVM unit tests via Gradle `test`, and resolved dependency/preview classpath
checks. The exact SDK Manager package is read from `compileSdkPackage` in the version catalog;
do not construct it from the numeric `compileSdk` value (API 37 uses `platforms;android-37.0`).
Validate SDK provisioning against the published package catalog when changing CI or SDK versions;
a local build with a preinstalled SDK does not verify a fresh runner's installation step.
JVM XML/HTML test reports are retained
as a workflow artifact for seven days, including on test failure.

CI does not run instrumentation, Compose rendering/capture tests, Android integration tests or
any emulator/device tasks. These remain separate local verification procedures below. Android SDK
tools are needed to compile the JVM test subjects; no emulator or system image is installed.

## Current capabilities

- Onboarding is Welcome, Compatibility, Permissions, and Ready. The Permissions screen explains the
  current limits and offers optional native notification permission, settings recovery, or skipping.
- Home sets the bass request and preferred Depth and displays the expected media output. Production
  external audio enhancement remains unavailable. Service status explains the request, native
  evidence, and recovery separately.
- Notifications opens Android's app notification settings and controls selected Depth visibility.
  Optional native status follows Home, with Details and a guarded Disable action. Notification
  access and audio eligibility remain independent. Quick Settings setup uses Android's add-tile flow,
  and the tile reflects actual processing availability.
- The diagnostic laboratory and simulated preview backend are debug-only. The separate session
  fixture supports controlled development tests. Release excludes the laboratory and simulation.

## Run real audio on debug Home

Current debug Home uses `SessionPlaybackBackend`, the standard player OPEN/CLOSE protocol and the
shared unchanged REFERENCE engine. No computer or supervisor authorizes its attachments. Release
remains gated because an abrupt process kill can leave enabled native processing behind.

1. Open Bass Noir and play music locally in a cooperating player. If Home is waiting, pause and resume
   playback to try to trigger a fresh session announcement. Multiple playback sessions are rejected.
2. Tap the strings. If Android requests microphone access, it is for the real playback-level meter;
   Bass Noir does not open microphone input. Denial/dismissal leaves the request off. Android app
   permissions are reachable from Home, including after further runtime requests are blocked.
3. Awaken registers the required silent audio execution notification. Android may only show its
   active-app indication when notification access is denied. Optional live-status notifications
   remain separately controlled by Settings. Notification access does not authorize audio.
4. The user-started execution service can continue while Home is in the background. Removing
   the task ends the request. The service is nonsticky; process startup never restores enhancement.
5. If the headroom guard holds neutral Depth, Home shows Waiting and explains that the selected Depth
   has not been applied. Volume indices are not authorization gates. You can cancel while waiting.
6. Dormant restores/releases native processing and removes execution ownership. After a process death
   during processing, restart the player to obtain a different session if cleanup remains uncertain.
   Reusing the same numeric session never clears that uncertainty.

Pixel 6a verification confirmed native REFERENCE Depth 40 and 53 on both channels, repeated
Awaken/Dormant cleanup, foreground execution after backgrounding Home, a five-second screen-off
trial, late playback activation after 23 seconds of Waiting, and real native permission dismissal,
denial, retry, grant and Activity recreation. Notification permission remained denied independently.
The longer, uninterrupted screen-off acceptance check is tracked separately.

**Production blocker:** a hard process kill retained an enabled DynamicsProcessing effect with zero
clients while the player continued. Bass Noir restart correctly refuses to attach, but cannot claim
that the orphaned effect stopped. End/restart the player session; merely restarting Bass Noir or
pausing/resuming the same session is insufficient. Start playback after restarting the player so
it announces its new session. If multiple stale claims remain, reopen Bass Noir before starting the
fresh player session. No automatic control reclaim is used. Native evidence and final verification
status are recorded in [verification record](verification/2026-12-16-development-baseline.md).

The service receives task removal explicitly (`stopWithTask=false`) and cancels the authoritative
request before stopping. Automatic stop-with-task was observed to bypass the intended cleanup path;
it must not be used as a substitute for native restoration. A force-stop, crash or operating-system
process kill cannot guarantee an application cleanup callback.

The debug runtime also installs a best-effort uncaught Java/Kotlin exception handler while its
backend is owned. Native operations and crash cleanup share a lock; fatal handling blocks later
writes, waits at most 500 ms for an in-flight operation to release the lock, attempts normal native
restoration, and always delegates the original exception to Android. Failure preserves uncertainty.
This is not a SIGKILL, native-crash or force-stop hook and does not guarantee a bounded native Binder
call. The surviving-external-effect case remains tracked separately as BN-001.

For repeatable real-device lifecycle checks, build/install the debug and application test APKs,
complete onboarding, grant monitoring through Home, and start a cooperating music player at a
conservative volume. Begin with Home Dormant and known-clean native state:

```sh
python3 scripts/verify-audio-lifecycle.py --serial DEVICE --scenario regular --evidence /tmp/noir-regular
python3 scripts/verify-audio-lifecycle.py --serial DEVICE --scenario background --seconds 180 --evidence /tmp/noir-background
python3 scripts/verify-audio-lifecycle.py --serial DEVICE --scenario fatal-crash --evidence /tmp/noir-crash
```

This optional host verification script drives real UI and records read-only native diagnostics; it
supplies no audio authorization and is never required for regular app use. Each output directory
must be new. It requires an unlocked English device with actual player announcements and headroom.
`--scenario hard-kill` deliberately sends SIGKILL and records an unresolved/blocked outcome separately;
run only when prepared to restart the player afterward. It never deletes a recovery journal.
The same verifier supports `--scenario interruption` and `--scenario task-removal`; the latter
requires exactly one identifiable Bass Noir card in Recents and rejects ambiguity.

`AudioRuntimeAcceptanceTest#realHomeDepthServiceStatusAndBothNativeStopActionsShareOneStore` is
opt-in with instrumentation argument `realAudioAcceptance=true`. It requires clean native state,
real playback, monitoring access and notification access, and exercises the real graph. The separate
`#realScreenOffMonitoringAndNativeStop` method uses `screenOffAcceptance=true`; it checks 120 seconds
of screen-off monitoring, stops using the real execution notification action, then wakes without
bypassing the lock screen. Restore any temporary notification access after testing. Pause playback
before the notification-only `StatusNotificationRuntimeTest` suite, and run it in a separate invocation
from real-audio tests; its request-coordination checks must not accidentally construct native effects.

## Historical diagnostic lanes

The sections below describe preserved debug experiments. Their host diagnostics and fixture consent
are not dependencies of current regular Home. The former Home supervisor is no longer selected by
variant wiring and its script cannot authorize the new backend.

## Guarded Reference profile and Home

The diagnostic laboratory attaches DynamicsProcessing to a positive session only after its existing
fixture consent checks or Spotify operator authorization and native preflight. The Reference profile
uses the original Pre-EQ bands, linear Depth mapping, zero input gain, and limiter. Attachment starts
at neutral Depth 0. The controller confirms enablement, native control, and channel configuration
before publishing activation or a new applied Depth.

The debug controller retains a native cleanup outcome after a run ends. Verified restoration means
the effect was still controlled when the saved post-attachment settings were read back and the
handle was released. Control loss and constructor errors can leave restoration unconfirmed. The
outcome describes the controller's handle and its saved settings. The native chain before construction
and the full external playback path still require independent evidence.

The Spotify and fixture stress trials require a valid mix peak below their existing stop threshold
before applying positive Depth. Readings are scoped to the authorized run and current Depth revision.
The watchdog treats a reading as stale after 750 ms. If capture ends or readings go stale while
boosted, the controller ends the run through the existing cleanup path. Depth 0 remains available
when the monitor is unavailable. The original Phase 0.6 fixture lane keeps its historical controls.
The monitor measures the output mix and supplies no proof of the target's signal or headroom.

To open **Fixture Home** in a debug build, keep Diagnostics and the same-signature session fixture
visible in split screen. Start observation before the fixture sends its targeted OPEN. In the fixture,
consent to the session. In Diagnostics, authorize the fixture test, confirm the isolated native effect
chain, and allow the existing spectrum meter. Select **Open guarded Fixture Home** with the Reference
profile and a known expected route. The dialog reuses Home's ViewModel and rendering with an isolated,
in-memory store. Its debug header shows readback-confirmed Depth separately from the slider.

After Awaken rechecks the lease and confirms native enablement at neutral Depth 0, a slider edit can
apply once the mix peak is below the conservative −3 dBFS diagnostic threshold. Dormant ends the
authorized run. Unconfirmed cleanup shows Interrupted and prevents another Home attachment. Leaving
the dialog, stopping observation, or backgrounding Diagnostics also ends the run. Regular debug
Home has a separate phone-only runtime, documented above.

On the Pixel 6a, the consented fixture run started at native Depth 0%, read back a Home slider
change to 48% on both channels, and verified restoration and release when Home returned to Dormant.
The native effect-chain inventory showed no remaining fixture chain after release.

## Legacy supervised Spotify diagnostics

The retained ADB supervisor and native diagnostics are for reproducing the earlier supervised
trial. Regular debug Home uses the phone-only setup above. The previous procedures are in the
ignored local documentation archive. Use the supervisor script's help for its supported options.

## Checks

Run from the repository root:

```sh
./gradlew ktlintCheck testDebugUnitTest :app:lintDebug :app:lintRelease
./gradlew --no-configuration-cache verifyResolvedProjectEdges verifyPreviewRuntimeClasspaths
python3 -B scripts/check_architecture.py
python3 -B scripts/check_preview_gallery.py
python3 -B scripts/check_repository.py
python3 -B -m unittest discover -s scripts
```

For application UI tests, use an attached device or emulator:

```sh
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest
```

## Repository hygiene

Keep authored source, portable documentation and dated verification summaries in Git. Build outputs,
Python caches, local SDK/IDE configuration, diagnostic runs and review exports stay ignored. Existing
local archives are retained; they are not dependencies of a clean checkout or regular Home.
`check_repository.py` rejects tracked local/generated artifacts and broken inline local Markdown
file links. It does not validate remote URLs, Markdown reference links or section anchors.

Keep verification outcomes in dated records and task status in [TASKS.md](TASKS.md). Do not remove
diagnostic tools merely because their earlier supervised path is no longer the default backend.
Before resuming real-device work, check current session/cleanup state; an old successful test or
archived session ID grants no attachment authority.

The existing Espresso runner has failed during startup on Android 17. If that occurs, record the
failure separately from app behavior. A native screenshot or manual walkthrough does not substitute
for a passing instrumentation test.

To check debug and release package boundaries after building both APKs, run
`scripts/check_release_boundaries.py` with the Android SDK `aapt2` binary, debug APK, and unsigned
release APK. The source scan, resolved dependency verification, and package inspection cover
different boundaries.

For a visual change, compare the named Compose states and exercise live navigation. Use a physical
device for spoken TalkBack, route behavior, system surfaces, and rendering performance. Keep test
captures, device identifiers, and raw diagnostics out of public documentation.

## Kotlin style

The root `.editorconfig` sets shared formatting. CI runs `./gradlew ktlintCheck`.
`./gradlew ktlintFormat` applies supported automatic fixes.

- Use explicit imports and a blank line between package and imports. Use import aliases for
  collisions. The project supplements ktlint's unused-import rule for Compose `width`, `height`, and
  `size` function imports.
- Leave one blank line after opening a nonempty class or object. Enums, sealed classes, interfaces,
  and companion objects start directly with their first member. Leave one blank line between
  functions.
- Use block bodies for named functions with explicit return types for values. Start values on the
  assignment line when they fit.
- Put declared parameters on separate lines. Keep short calls inline and use one argument per line
  when a call wraps. Use named arguments where the callable and parameter names are known.

## Targeted onboarding review

See [verification record](verification/2026-12-16-development-baseline.md) for recorded results and
verification limits. `OnboardingReviewCaptureTest` renders static fixtures on a real device without
writing preferences or attaching audio. `OnboardingRuntimeTest` exercises the actual centralized app
navigation with isolated preference views and the unavailable backend using native accessibility
interactions. This avoids the known Android 17 Espresso initialization issue. `OnboardingPermissionRuntimeTest` separately drives the real Android notification permission dialog,
including dismissal, denial, explicit retry, grant, recreation and settings recovery. Onboarding
requests optional POST_NOTIFICATIONS on API 33+ independently of audio; API 31–32 offer settings
when notifications are blocked. No permission dialog is automatic, and skipping never blocks setup.
Existing installs that completed onboarding continue to Home; use a fresh install/test graph to
review first-run onboarding rather than erasing personal preferences. Settings → Notifications →
Android notification settings remains available afterward. After setup, granting access enables
optional native status delivery; it does not enable audio enhancement.

### Reproduce native notification permission verification

Build/install the debug application and `:app:assembleDebugAndroidTest` APKs and complete initial setup once,
and leave the device unlocked in English with supervised audio fully cleaned up. Run:

```sh
python3 scripts/verify-onboarding-permissions.py --serial YOUR_SERIAL --evidence NEW_EVIDENCE_DIRECTORY
```

The script requires an explicit device, rejects policy-controlled permission and incomplete debug
audio cleanup, snapshots the existing permission choice and preference-file hash, exercises real
OS dialogs/settings with isolated onboarding preferences, and restores/verifies the original choice.
It never clears app data. Keep the device idle while the test interacts with native prompts. API 31–32
legacy branches have JVM policy coverage; this native dialog suite requires API 33+. The notification
publisher and audio attachment are independent; granting this permission allows status delivery
after setup but does not enable audio attachment.


### Reproduce native status delivery verification

Build and install the debug app and application test APK, complete initial setup once, and leave
supervised audio fully cleaned up. Keep the device unlocked in English and run:

```sh
python3 scripts/verify-status-notifications.py --serial YOUR_SERIAL --evidence NEW_EVIDENCE_DIRECTORY
```

The script requires API 33+, records permission flags and the preference-file hash, grants optional
notification access temporarily, runs actual Android notification presentation/actions/expiry tests,
and restores/verifies the previous permission and settings. It never clears app data or supplies an
audio preflight response. The native fixtures feed an isolated PlaybackStore and both isolated
preference views; their Awakened artwork is presentation evidence, not real enhancement proof.
Separate tests use the real app's unarmed backend to exercise Disable, stale-action rejection,
Details navigation, dismissal and recreation. Captures retain only Bass Noir's card from System UI.
See [verification record](verification/2026-12-16-development-baseline.md) for results and remaining limits.

For normal use, allow optional notifications during onboarding, or enable them under Settings →
Notifications → Android notification settings. Return to Bass Noir to refresh status. Show Depth
controls whether the selected Depth appears in the title. Details opens Service Status; Disable
request follows the normal guarded stop/cleanup path. Closing status suppresses the current request;
a new request may show it again. Denial does not block Home. Status expires without renewal if the
process stops; it grants no background audio lifetime. The debug experiment still requires its
existing host preparation, fresh attachment authorization and visible-Home safeguards.
