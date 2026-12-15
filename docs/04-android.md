# Android development and verification

The app uses Kotlin and Jetpack Compose. Koin assembles the application graph, DataStore persists
supported preferences, and one audio store owns user requests and processing evidence. Module
boundaries and destination conventions are documented in
the [architecture blueprints](blueprints/README.md). Dependency and SDK versions live in
the [version catalog](../gradle/libs.versions.toml).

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
the dialog, stopping observation, or backgrounding Diagnostics also ends the run. Release Home still uses the unavailable backend. Debug regular Home also supports the supervised
Spotify lane described below.

On the Pixel 6a, the consented fixture run started at native Depth 0%, read back a Home slider
change to 48% on both channels, and verified restoration and release when Home returned to Dormant.
The native effect-chain inventory showed no remaining fixture chain after release.

## Supervised Spotify through regular Home (debug only)

Install the debug APK and connect the Pixel 6a with USB or wireless ADB. Start Spotify playback locally,
choose speaker output, and use a comfortable listening volume. Volume and mute are not preparation
requirements. For diagnostic readback, use `adb shell cmd media_session volume --stream 3 --get`.
The shell volume setter can be clamped by Android; use the phone's volume buttons instead. Keep other
players and Diagnostics stopped. Complete onboarding normally if this is a new install.

From the repository root, run:

```sh
python3 -B scripts/spotify-home.py --serial YOUR_ADB_SERIAL --route speaker \
  --arm --evidence /private/tmp/bass-spotify-session-1
```

Regular Home uses the generic debug `SupervisedPlaybackBackend`; the host helper currently performs
Spotify-specific ownership verification. Player-specific trial types retain their names. Reusable
processing adapters are named for their responsibilities, while verified compatibility remains
explicitly scoped to the tested player and device.

Home authorization is independent of media volume. Use the full device volume range, including
zero and mute, without rearming or changing the host command. There is no exact-index check,
ceiling, mute check or requirement for matching volume diagnostics. The old `--level` and
`--max-level` arguments have been removed from this supervisor. Volume never changes DSP configuration.
Independent AudioService/policy route checks and the actual Spotify output-thread check still apply.
Live output-mix headroom monitoring remains mandatory and can stop processing at any listening
volume; this change does not bypass it or establish full-volume listening safety. Keep volume
choices out of attachment authorization; regression checks must cover zero, mute, the full index
range and absent/changing volume diagnostics while retaining route and cleanup checks.

If Home says **Unavailable** while Spotify is playing, check the supervisor's latest `Rejected
preflight` line first. Volume is not a rejection reason. Resolve the reported session, route or
effect-chain issue, return Home to Dormant, then tap Awaken again. Playback in the background alone
does not satisfy the preflight. A changed session or route needs
fresh preparation as described below. Native rejection details stay in the host diagnostics so the
finalized production Home is preserved.

UI/permission verification deliberately leaves audio unarmed. Finishing those tests or installing a
new APK does not prepare a Spotify experiment. Before handing the device back for audio use,
restart the supervisor for its current ADB serial and verified route, confirm `Supervisor ready`,
and verify a fresh Home attachment and Dormant cleanup. Keep the supervisor running afterward.
A passing notification test or an enabled notification permission is never evidence of audio readiness.

Restarting or killing Bass Noir while Awakened is not a clean shutdown. Android can retain a
DynamicsProcessing chain with zero clients after the process exits. On restart, the persisted
`uncertain` marker blocks attachment until existing cleanup verification succeeds; a running host
supervisor does not override it. Use Dormant and wait for verified cleanup before closing the app.
Reinstalling Bass Noir does not release Spotify's existing native session or its orphaned chain.
If a clientless chain remains, stop Spotify completely, verify that the native chain inventory is
empty, reopen Spotify and resume playback, then restart the supervisor for the fresh session.
If the original Bass Noir data is retained, tap Interrupted to **Recheck cleanup** after releasing
the stale session. The request is already off in this state; the app must verify the empty chain
before it can display Dormant. The existing hero exposes a button action and a localized explanation,
not an inert switch. During verification it is disabled to reject duplicate checks. Failure remains
Interrupted with the recovery instruction. A newly started supervisor can verify cleanup before
any new track has been armed; it never attaches an effect to perform recovery. Never delete the marker or construct
another effect to reclaim control. This restart limitation is part of the debug experiment, not
production restart support.

Use a new evidence directory for each invocation. The script opens regular Bass Noir and grants the
debug output-mix meter permission through ADB. It records private native preflight/cleanup evidence
outside the repository. `--arm` explicitly authorizes the operator experiment; each Home Awaken tap
then authorizes one attachment after fresh native verification. Keep the terminal running and the
phone unlocked with Bass Noir visible. No laboratory Home or ongoing ADB taps are needed.

Reinstalling Bass Noir resets the debug output-mix meter's RECORD_AUDIO grant. The armed
supervisor re-establishes that grant before every attachment preflight, including when the app was
reinstalled while the supervisor stayed running. Native code independently checks the grant
after preflight and before constructing DynamicsProcessing. Missing access rejects attachment
without enabling an effect; failures creating the monitor despite permission still trigger normal
restoration and verified cleanup. Never bypass the meter or automatically prompt for microphone
access in production. This grant is solely for real debug output-mix measurements. Regression
verification must cover permission reset after supervisor startup, failed grants and no permission
changes during active/cleanup checks. Reinstalling while active still requires releasing any orphaned
Spotify effect chain as described above; permission preparation cannot clear that chain.

1. Set a modest Depth, then tap the Home hero to Awaken. The effect starts neutral and applies Depth
   only after the live peak monitor confirms headroom. Native readback validates both channels.
2. Adjust Depth normally. This writes the existing REFERENCE native parameters; it does not change
   the DSP design. Signal Path remains Android's expected output, without stronger effect claims.
3. Tap the hero for Dormant. Wait for Dormant and `cleanup verified` in the terminal before another
   Awaken or before closing the supervisor. Every new attachment gets fresh checks automatically.
4. Stop with Dormant first, then Ctrl-C in the terminal. For an emergency, tap Dormant immediately.
   Loss of host, route, playback, native control or live headroom also stops enhancement.

The supervisor pins the native session/port/track on its first verified attachment. A new native
track/session needs a new invocation and authorization. Pausing, buffering, other active playback,
conflicting effects, changed route or ambiguous session/effect dumps fail closed. Returning to Dormant and
Awakening can work within the same pinned session once playback is stable. An Interrupted cleanup
blocks attachment. Reconnect the supervisor to complete a pending chain check in the same process;
a crash or unconfirmed native restoration requires operator investigation, not deleting the marker
or silently retrying. This helper is deliberately limited to the tested native dump format.

Device verification: on the Pixel 6a with real Spotify playback at speaker media index 2/25, regular
Home enabled DynamicsProcessing with native REFERENCE readback at 27% and 55% Depth on both channels.
The 65 Hz gains read back as +1.62 dB and +3.30 dB, with unchanged zero input gain and limiter settings.
On the final APK, two consecutive attachments to the same verified native Spotify session/port/track
both applied 43% Depth (+2.58 dB at 65 Hz on both channels), then Dormant verified restored native
settings and an empty chain inventory. Each attachment had its own successful preflight. A live Home slider update from 43% to 32% also read back on both channels. Suspending the host
stopped enhancement and removed the native chains; cleanup remained blocked until host reconnection
verified the empty inventory. Reconnection completed cleanup without reattaching. The native
attachment never targeted Session 0. Only speaker output was verified in this milestone.

Earlier wireless volume checks at indexes 2–6 and a Home Depth change from 32% to 47% read back on
both native channels. Dormant verified restoration and empty chains; a second attachment to the
same native session/port/track required another successful preflight and verified cleanup. These
checks use the unchanged REFERENCE profile. The former exact-index/ceiling policies are removed.
The current script regression suite accepts all indexes 0–25 in both muted and unmuted diagnostics,
including absent or conflicting volume fields, while still rejecting missing or conflicting routes.

With volume-independent authorization installed on the host, real Spotify playback on the Pixel
remained Awakened at media index 0. Dormant verified native restoration and empty chains; another
Awaken at 0 required a fresh successful preflight. The same attachment remained Awakened when
volume rose to 7, above the previous ceiling, then returned to 3. Native inventory contained only
the owned positive-session DynamicsProcessing effect and the Session 0 mix monitor. Both native
channels matched REFERENCE Depth 47%. No high-volume listening test is implied by the script's
full-range unit coverage.

The device initially retained a marker from a retired session after an earlier process restart.
Home blocked attachment. Operator investigation recorded that the old native session was absent
and all native/device effect inventories were empty both before and after stopping the app. Only
then was the stale marker archived with that evidence for a fresh process and fresh authorization.
This establishes no surviving effect, not historical restoration readback. Routine setup does not
perform this recovery; never clear a marker solely to make Awaken available.

Current host validation: 32 Python tests, architecture checks and packaged debug/release separation
passed. Prior APK validation: 84 app JVM tests passed, along with ktlint, Android debug/release lint,
architecture edges and packaged debug/release separation. The application instrumentation run had
10 passes, 7 skips and 19 failures at the existing Android 17 Espresso initialization error
(`InputManager.getInstance` missing). Those UI tests did not validate application behavior; the real
Home/Spotify checks above used direct ADB interaction and native diagnostics.

## Checks

Run from the repository root:

```sh
./gradlew ktlintCheck testDebugUnitTest :app:lintDebug :app:lintRelease
./gradlew --no-configuration-cache verifyResolvedProjectEdges verifyPreviewRuntimeClasspaths
python3 -B scripts/check_architecture.py
python3 -B scripts/check_preview_gallery.py
python3 -B -m unittest discover -s scripts
```

For application UI tests, use an attached device or emulator:

```sh
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest
```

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

See [the review report](reviews/onboarding/README.md) for native captures, comparison results and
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
See [the delivery review](reviews/notifications/README.md) for results and remaining limits.

For normal use, allow optional notifications during onboarding, or enable them under Settings →
Notifications → Android notification settings. Return to Bass Noir to refresh status. Show Depth
controls whether the selected Depth appears in the title. Details opens Service Status; Disable
request follows the normal guarded stop/cleanup path. Closing status suppresses the current request;
a new request may show it again. Denial does not block Home. Status expires without renewal if the
process stops; it grants no background audio lifetime. The debug experiment still requires its
existing host preparation, fresh attachment authorization and visible-Home safeguards.
