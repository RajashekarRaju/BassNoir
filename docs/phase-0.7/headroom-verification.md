# Phase 0.7.2.1 · Verification and private evidence

Implementation commit: `96cf4e7` (existing branch, baseline `8e9c367`).
No production implementation or new boosted Spotify experiment was performed.

## Final checks · 27 November 2026

```sh
./gradlew :app:testDebugUnitTest :session-fixture:testDebugUnitTest \
  :app:assembleDebug :app:assembleRelease :app:assembleDebugAndroidTest \
  :app:lintDebug :app:lintRelease :session-fixture:assembleDebug :session-fixture:lintDebug
python3 -B -m unittest discover -s scripts -p 'test_*.py'
git diff --check
adb -s emulator-5554 shell am instrument -w \
  com.developersbreach.bassnoir.test/androidx.test.runner.AndroidJUnitRunner
```

| Check | Result |
| --- | --- |
| Existing plus new app JVM tests | 66 passed; original 59 preserved |
| Fixture JVM stress-signal tests | 4 passed; deterministic bounds, headroom ratio, stereo, bursts and independently projected frequencies/amplitudes |
| Collector tests | Existing 10 passed |
| Offline analysis test | 1 passed; revision grouping, invalid readings and over-scale count |
| Builds | Debug, release, debug Android test and fixture debug succeeded |
| App debug / release lint | 0 errors; 21 / 20 warnings |
| Fixture debug lint | 0 errors; 16 warnings |
| Android integration | 6 of 7 passed on muted API 37 emulator |
| Known Espresso failure | Launcher test failed during initialization: missing `InputManager.getInstance`; retained separately from the six passing tests |
| Release exclusion | DEX contains none of `PARTIAL_MINUS_3`, `FULL_MINUS_6`, `HeadroomProfile`, `SpotifyCandidate`; markers present in debug |
| Reference preservation | DynamicsProbeProfile file has no diff against `8e9c367`; default/reference native write path retained |
| Original private evidence | All 122 existing manifests, 598 entries, verified; zero checksum failures |
| New archive | All 29 entries verified, including source snapshots, revision metadata, meter analysis, JVM XML, lint, build and instrumentation logs |
| Physical speaker/A2DP | Not run; no physical device connected |
| Original physical Phase 0.6 suite | Not rerun: reference DSP behavior unchanged. Shared meter cadence still needs physical regression |

The new Android test creates an app-owned stereo AudioTrack without playing it, constructs each
profile in turn, checks native 0→50→100→50→0 gain/stage readbacks on both channels and releases
each handle plus the track. It establishes native configuration on the emulator, not frequency
response, limiting, audible artifacts or separate-UID headroom results. Existing separate-UID
announcement delivery and consent-refusal integration tests also passed.

The emulator fingerprint was
`google/sdk_gphone64_arm64/emu64a:17/CE2A.260420.051.A2/16418371:user/release-keys`.
It ran with host audio disabled. No physical device, Bluetooth route, media volume or listening
observer applies to this host-only record. Installed debug base.apk was independently pulled and
hashed equal to the local artifact before archiving. No fixture stress sound was played.

The attempted `testReleaseUnitTest` task is unavailable in this project's current Android plugin;
release verification uses its build, lint and DEX inspection. Initial restricted Gradle/ADB access
was resolved through authorized tool escalation; there is no remaining build-access blocker.

## Artifacts

| Artifact from implementation revision | SHA-256 |
| --- | --- |
| Debug / independently pulled installed debug | `008ac4dcf139dfb68c31ce40d93f9bd5dacb40c8538a006049e3c48ef873a5e0` |
| Release unsigned | `c9e2e5b73824e757d77323cffbf8a90dfdaca96e4e2ad9f957a285e56da65920` |
| Fixture debug | `20014e8ab9d063114f8a8460f5f0743565c85d6d5d432c046d2eb53bfe33d371` |
| Android instrumentation | `3ae275724fdbf590f9dcf79042a7929e9646a0e8507a06b305e25e7055de0fe1` |

Debug experiment controls are in the debug source set. The shared engine and meter helpers have
no release call site selecting an experimental profile. Release keeps the historical manual
feasibility UI and its existing permissions; this phase does not convert it into a production app.
The fixture continues to disable its release variant. No dependency or SDK versions changed.

## Archive location and integrity

Original Spotify evidence remains in the private existing archive:
`research-evidence/phase-0/runs/bluetooth-earphones/2026-11-27/a171be61-c9c4-47c6-b15a-59e004f0f8d5/`.
Its whole manifest was verified before independently deriving the six native peak maxima.

The new private record is:
`research-evidence/phase-0/runs/offline-analysis/2026-11-27/852510bb-c07d-488d-87d3-edd333ceb8af/`.
It uses the existing ignored archive hierarchy, owner-only permissions, `run.json` provenance and
`SHA256SUMS`. Its kind is `offline-source-and-host-verification` and status is
`host_verified_physical_validation_incomplete`; it is deliberately not a fabricated device-capture
run. No collector was started without a physical experiment. Original captures remain untouched.

The new manifest SHA-256 is
`a9687fba4958c01d7af5cd7b7ba8dc6403f05ebf94574f04af34d1353ad8ae59`.
Verify from inside that private directory with `shasum -a 256 -c SHA256SUMS`.
Private raw files and sensitive playback information were not staged or committed.

## Next research and gate

Finish Phase 0.7.2.1 physical fixture validation using the predeclared
[protocol](headroom-limiter.md#predeclared-physical-protocol-and-acceptance-criteria), including
higher-resolution downstream measurement feasibility, native history washout, transition latency,
steady/transient/unequal-stereo response, route regression and listening observations.
Do not call these results clipping-free based on sparse polling.

Review the [ownership blocker](session-ownership-risk.md) before committing to ordinary-player
production attachment. Only after explicit review may Phase 0.7.2.2 adaptive research be considered.
No continuous adaptive loop, user-facing headroom notification, broader app compatibility,
persistent attachment, Phase 0.7.3 or production service follows automatically.

## Physical continuation checkpoint

[Review corrections and connected-Pixel no-playback verification](physical-headroom-validation.md)
record commit `4225273`, revised safeguards, verified installed APKs and the pending acoustic gate.


## Measurement-capability continuation

[Measurement capability and quiet physical validation](measurement-capability.md) records the
authorized speaker repeat, applied-level gate, fixture-only capture placement, quiet gain-placement
calibration and finite three-profile research. Earlier pending/incomplete checkpoints above remain
historical records and are superseded only by explicit later verified results. Production approval
and the atomic shared-effect isolation gate remain closed.


### Physical continuation review stop

The [measurement-capability report](measurement-capability.md) now records speaker 20/20 at
separately authorized, verified 14/25, calibrated quiet .025/.05 track and media 8/10 gain ratios,
an upstream fixture-only PCM tap, and 18 accepted single-tone profile runs. The first quiet
composite run stopped on the preserved global guard during notification overlap; its cancelled
archive remains intact. Composite overall level, downstream limiter/transient/stereo performance
and perceptual benefit remain unverified. Physical playback stopped for review. No profile is
recommended; production approval remains withheld and the public atomic shared-effect isolation
blocker remains unresolved.
