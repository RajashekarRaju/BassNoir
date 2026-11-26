# Phase 0.6 consolidation and verification

The diagnostics environment remains the launcher entry point for the feasibility app.
The consolidation organizes code and adds regression coverage around the existing methodology.
The [experiment record](02-controlled-experiments.md) remains the reference for the original
physical-device conditions and results.

## Boundaries

The original implementation placed all probe Kotlin sources under `feasibility`. The new
packages stay within the same Android module and namespace.

| Package | Responsibilities |
| --- | --- |
| `audio.engine` | BassBoost, Equalizer and DynamicsProcessing wrappers, their common effect/readback types, and the DynamicsProcessing profile. The engine wrappers have no dependency on Compose, capture or the runner. |
| `audio.session` | Session mode and target, permitted engine/mode combinations, and route identifiers for diagnostic output. |
| `feasibility.probe` | Manual controller and state, native attachment/playback wiring, and the generated test tone. The controller remains the serialized owner of the request and effect lifecycle. |
| `feasibility.diagnostics` | Automated case sequencing, measurement validation and baselines, three-second power windows, and event formatting. The runner reads the same published capture state the app uses and can be driven by a deterministic test capture. |
| `feasibility.visualization` | Visualizer instances, capture polling and decoding, separate live smoothing, and waveform-derived measurements. |
| `feasibility.ui` | Activity lifecycle and permission wiring, the manual screen, spectrum plots, automation controls, and debug Compose previews. |

The flat package tied reusable effects to feasibility state and instrumentation. Effect
contracts and the profile now live with the engines. DynamicsProcessing accepts an optional
event callback, so it retains validation and the same lazy diagnostic formatting without
depending on the structured logger. Attachment and controlled playback still meet in the probe
backend. The capture monitor remains the only owner of Visualizer handles, including the
release/recreate hook for REVERSED.

The launcher class and manifest entry keep their existing identity.
`FeasibilityActivity` owns the lifecycle ordering, permission request, route resolver and
Compose wiring. The manual screen and spectrum were available in release before consolidation.
Keeping them available preserves that variant’s behavior. `MODIFY_AUDIO_SETTINGS` is used for
the audio effects and `RECORD_AUDIO` is used for Visualizer. Debuggability still gates the manual
experiment selector, automated diagnostics and structured diagnostic output. Previews stay in
the debug source set.

## Regression coverage

- The existing controller, paired FFT, waveform, window and schedule tests move with their
  packages. Added characterization covers exact generated PCM values at full and half amplitude,
  DynamicsProcessing gain and limiter defaults, independent smoothing, format invalidation,
  and interruption followed by repeated cleanup.
- Additional host tests cover BassBoost and Equalizer mapping, inclusive Equalizer band
  selection, the full automated sequence, cross-case and within-case baselines, stale and
  incomplete windows, a failed per-channel readback at positive Depth, route and activity
  cancellation, cleanup, and the structured event fields the collector uses. The virtual clock
  uses the coroutine test library at the app’s existing coroutine version, through the JVM test
  dependency only.
- The framework instrumentation tests construct the neutral channel template and the actual
  Android Pre-EQ and limiter configuration objects at 0%, 50% and 100%. A live effects test still
  needs a device for per-channel native writes, verification, ownership changes and restoration.
  The instrumentation APK also includes a debug launcher smoke test.
  [Framework tests](../../app/src/androidTest/java/com/developersbreach/bassnoir/audio/engine/DynamicsFrameworkConfigTest.kt) ·
  [Launcher test](../../app/src/androidTest/java/com/developersbreach/bassnoir/feasibility/ui/FeasibilityLauncherTest.kt)

## Validation commands

```sh
./gradlew :app:test :app:assembleDebug :app:assembleRelease :app:assembleDebugAndroidTest :app:lint :app:lintRelease
(cd research-evidence/phase-0 && shasum -a 256 -c SHA256SUMS)
git diff --check
```

The 23 original JVM tests passed before relocation. Six new characterization cases also passed
against the pre-refactor implementation. The baseline assembled debug and release and passed
Android lint with existing findings. The initial offline baseline could not resolve the lint
tool. Allowing Gradle to fetch it resolved that environment issue.

After consolidation, 37 JVM tests passed. The debug, release and debug instrumentation APKs
built. Debug and release lint each reported zero errors. Warnings include the existing obsolete
AndroidX lint registry and dependency recommendations, including a newer version of the
test-only coroutine library. The current test dependency matches the app’s resolved coroutine
version. APK inspection confirmed the launcher and both audio permissions for both variants.

Kotlin test and APK compilation cannot establish native AudioFlinger ordering, Android effect
control or acoustic response. This checkpoint had no attached ADB device, so the physical-device
suite, runtime instrumentation and visual preview rendering remain outstanding. Follow the
[reproduction guide](05-reproduce-diagnostics.md) for same-device speaker and Bluetooth runs
when hardware is available.

## Evidence handling

The original Python collector is preserved. A fake-ADB smoke check exercises device selection,
Logcat arguments, the deduplicated 100% trigger, both dump services and output filenames.
The raw evidence catalog and checksum manifest are retained. The 14 historical source captures
under `bassnoir-run/` were already tracked in Git. The 15-file private archive under
`research-evidence/phase-0/runs/` remains ignored. Review repository access before sharing any
branch that contains the historical dumps. [Evidence catalog](../../research-evidence/phase-0/raw-diagnostic-archive.md)
