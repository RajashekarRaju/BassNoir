# Phase 0.7.1 · External audio session discovery

Bass Noir’s Phase 0.6 effect and diagnostic baselines are `3bc0b30` and `a8da252`.
Phase 0.7.1 observes whether external playback and session announcements can be seen by an
ordinary Android app. The laboratory’s existing manual probe and 20-step suite remain available.
[Phase 0 research record](../phase-0/README.md)

- [Public API research](public-api.md)
- [Device observations and limits](observations.md)

## Discovery architecture

The app compiles and targets API 37 and supports API 31+. The new panel and platform adapter
are in the app’s debug source set. The release variant supplies an empty panel slot and
contains no session-discovery receiver or observer. No manifest receiver was added.

- `feasibility.session.AndroidExternalSessionPlatform` registers a context receiver for OPEN
  and CLOSE and an independent AudioManager callback. Both use the main looper. The receiver
  is exported while registered so another app’s announcement can reach it.
- `feasibility.session.ExternalSessionObserver` owns registration, one observation ID, the
  initial public playback query, subsequent callback snapshots, and cleanup. Stop or loss of
  the activity’s started lifecycle unregisters both listeners. Queued callbacks are checked
  against the observation ID. The UI retains the last 24 observations. The session-state
  matcher retains up to 64 IDs. Clear history also resets the matcher and the visible counts.
- `feasibility.session.AnnouncementHistory` validates integer session IDs greater than zero,
  required package strings, and optional content values. It distinguishes unreadable extras,
  missing and invalid fields, duplicated actions, unmatched CLOSE, conflicting packages, and
  sender mismatch. It treats receipt order as local evidence. A CLOSE before its OPEN can
  also mean the OPEN preceded observation, was never sent, was dropped, or was evicted.
- `feasibility.diagnostics.ExternalSessionDiagnostics` emits `EXTERNAL_*` events under
  `BassNoirDiag` with `observation_id`. The data model has no effect-controller or playback
  mutation reference. A verified delivery sender establishes who sent that delivery. Session
  ownership and authorization remain separate questions.
- `feasibility.ui.ExternalSessionDiscoveryLab` hosts controls and the bounded timeline.
  Playback counts and attributes identify no individual player.

A development-only APK named **Bass Noir Session Fixture** has a separate application ID and
UID. Its 48 kHz mono PCM fixture reproduces the existing full-amplitude tone specification.
Playback and announcement buttons are independent. The sender can target Bass Noir’s package
or use an implicit broadcast, and can opt in to identity sharing on API 34+. The fixture’s real
AudioTrack session ID is displayed and logged separately for correlation.

## Reproduce

Build and install the separate debug applications. The fixture is marked test-only.

```sh
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest :session-fixture:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r -t session-fixture/build/outputs/apk/debug/session-fixture-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
```

Stop unrelated playback and leave Phase 0.6 Dormant. Use a fresh collector invocation and a
new observation for each experiment. For example:

```sh
python3 scripts/collect-diagnostics.py --kind external-session --phase 0.7.1 \
  --experiment B --playback-app com.developersbreach.bassnoir.sessionfixture \
  --commit "$(git rev-parse HEAD)" --variant debug --apk app/build/outputs/apk/debug/app-debug.apk
```

Start observation with the laboratory visible. For manual use, keep both apps visible in
Android split-screen where the device supports it. The bounded fixture scenarios also work
by launching the fixture and promptly returning to Bass Noir before pressing **Start
observation**. In this setup, the fixture schedules actions internally using public Android APIs.
ADB is only the researcher’s launch and verification tool.

```sh
adb shell am start -W -n com.developersbreach.bassnoir.sessionfixture/.FixtureActivity --es scenario B
adb shell am start -W -n com.developersbreach.bassnoir/.feasibility.ui.FeasibilityActivity
```

The predefined cases begin playback after six seconds, except `A_BEFORE`, which starts
immediately. The tone stops ten seconds after starting. A is playback-only. B and `B_PRIVATE`
send package-targeted OPEN and CLOSE with and without identity opt-in. C sends implicit
announcements. D closes the old session and opens the recreated one. E sends unmatched CLOSE,
missing and zero-ID OPEN, repeats valid OPEN/CLOSE, and reports a mismatched package.
Press **Stop observation** to complete the capture. The collector takes two independent
native dumps around the first non-empty public snapshot, if there is one. The archive includes
one raw log, a private sidecar and checksums. An expected route used for the archive folder
is distinct from the actual route of a specific player. [Private evidence catalog](../../research-evidence/phase-0/raw-diagnostic-archive.md)

For sustained fixture playback on Android 17, keep the fixture visible in split screen.
The Pixel 6a muted hidden fixture playback under Android's background audio rules even
when the AudioTrack still existed. The timed launch remains useful for testing delivery
while the lab is visible. [Android 17 background audio hardening](https://developer.android.com/about/versions/17/changes/bg-audio)

For ordinary apps, use one known playback source at a time and test starting playback
before and after registering the observer. Record the app/version only when known, and
keep the verified receiver window visible. Avoid correlating an anonymous configuration
with any package without an independent controlled check. An absent announcement in a
single window is an observation about that window.

Use separate runs for the initial active query, playback after registration, and
lifecycle exit. In the visible playback window, exercise pause, resume, a next-item
transition, and playback termination. Timestamp controls and use native playback
snapshots to verify they took effect. Record an unsupported or unconfirmed control as an
attempt. To verify lifecycle cleanup, keep the player going and move Bass Noir out of
view. The collector archives `stopped_by_lifecycle` as the expected terminal state for
that case. A new observation is needed after returning to Bass Noir.

Run the Android tests with the fixture installed:

```sh
adb shell am instrument -w com.developersbreach.bassnoir.test/androidx.test.runner.AndroidJUnitRunner
```

The new tests use public registration and a package-targeted Android delivery, including
a separate fixture UID. The existing Espresso launcher test remains in the suite.

[Phase 0.7.2 controlled external attachment](external-attachment.md)

[Phase 0.7.2 controlled Spotify attachment](spotify-attachment.md)

## Phase 0.7.2.1 review gate

Phase 0.7.2 is successful feasibility with production approval withheld.

- [Headroom and limiter investigation](headroom-limiter.md)
- [External session ownership risk assessment](session-ownership-risk.md)
- [Verification and private evidence](headroom-verification.md)

Physical stress validation remains incomplete. Review the platform blocker before any production
attachment work. Phase 0.7.2.2 and Phase 0.7.3 require explicit research review and approval.

[Physical continuation and review corrections](physical-headroom-validation.md)


## Measurement-capability continuation

[Measurement capability and quiet physical validation](measurement-capability.md) records the
authorized speaker repeat, applied-level gate, fixture-only capture placement, quiet gain-placement
calibration and finite three-profile research. Earlier pending/incomplete checkpoints above remain
historical records and are superseded only by explicit later verified results. Production approval
and the atomic shared-effect isolation gate remain closed.


Physical review status: [measurement findings](measurement-capability.md) include the
completed speaker reference repeat and three-profile quiet single-tone comparison. Supported PCM
capture is upstream on this Pixel path. Composite playback was cancelled by the existing guard
while notification audio was active, and physical research stopped for review. No production
approval, profile recommendation or subsequent phase is implied.

## Phase 0.7.3.0 production architecture review

Phase 0.7.2.1 is paused and partially validated at `a5ab256`. Adaptive bass work in
Phase 0.7.2.2 remains deferred. The authorized
[production attachment assessment](production-attachment-feasibility.md) evaluates the public
effect controller architecture and three positive-session engines. The assessment found no
acceptable standalone production path for arbitrary third-party playback and stops for review.

## Phase 0.7.3.1 cross-layer source review

[AOSP audio architecture and practical feasibility](aosp-audio-architecture.md) traces the DSP
engines, Visualizer and HAL, compares documented equalizer compatibility models, and proposes
bounded protocol and offline tests for review. A standard-contract standalone app remains a
research candidate. Production approval remains withheld under the existing session ownership
and shared-effect isolation requirements.

## Phase 0.7.3.2 standard controller provenance

[Result-based panel and broadcast comparison](standard-effect-controller-provenance.md)
records the observation-only debug matrix on API 34 and 37. The Activity result channel
corroborated a participating caller. The reported session and shared-engine isolation remain
unverified by that channel, so the production gate stays closed.

## Phase 0.7.3.4 controlled shared-effect ownership

[Idle fixture ownership validation](shared-effect-ownership-validation.md) records the
Android 14 and 17 matrices. Equal-minimum-priority handles took control for all three
effect types. DynamicsProcessing also changed sentinel settings and retained a native
client after a denied constructor on both images. Production attachment remains withheld.
