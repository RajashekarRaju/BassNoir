# Reproduce the automated diagnostics

## Prepare the device

1. Build and install the debuggable app you intend to verify, and use an authorized physical
   device. Record the commit used to build the APK. From the repository root, use
   `./gradlew :app:assembleDebug :app:assembleDebugAndroidTest` for the app and instrumentation APKs.
2. Select the output route and stop unrelated playback. For the original Phase 0.6 Pixel
   baseline, AudioPolicy recorded media volume **16/25** on built-in speaker and **10/25** on
   Bluetooth A2DP. Use the same device and media settings when comparing against that baseline.
   Confirm the actual track route in the resulting run. Keep route, media volume and foreground
   activity stable until the run ends.
3. Open **Bass Noir Diagnostics** from the debug launcher and put the probe in Dormant with the
   manual tone stopped. If needed, grant the Visualizer's
   audio permission through the app prompt, then stop the tone before starting the automated
   run. Run instrumentation separately from a capture. Launching another activity while the
   runner is active can cancel the run.

## Collect and archive

Use Python 3.9 or newer and ADB. The collector creates a private staging directory by default.
You can pass an explicit path as the first positional argument. A capture directory may be new
or empty. The collector rejects a non-empty directory and paths inside the private archive.
Use one collector invocation and one app execution per run.

```sh
python3 scripts/collect-diagnostics.py \
  --phase 0.6 --purpose "post-consolidation physical regression" \
  --commit "$(git rev-parse HEAD)" --variant debug \
  --apk app/build/outputs/apk/debug/app-debug.apk \
  --expected-route mobile-speaker
```

Wait for **Ready**, then tap **Run all diagnostics**. The collector reads until the first
observed run's terminal event, waits for snapshots, and archives the capture. Allow about
2–3 minutes. For the Bluetooth run, invoke it again with `--expected-route bluetooth-earphones`.
Routes can be tested in either order. For another ADB device, add `--serial DEVICE_SERIAL`.
For additional routes, omit the expectation or give the actual archive route label.
If you use a build from a different checkout, supply the build's commit rather than the
collection checkout's HEAD. The optional APK checksum identifies the file supplied to the
collector, so point it to the APK you installed.

The file `bassnoir-diag.log` uses the existing `BassNoirDiag` events. The collector requests
`media.audio_flinger` and `media.audio_policy` at the 100% Depth step of ORIGINAL, REVERSED,
and INDIVIDUAL. It keeps the original filenames and output bytes. To intentionally stop a run,
use the app's **Stop diagnostics** so the collector can record the terminal event. If the phone
disconnects or you stop collection first, the collector archives the available data as incomplete.
A capture without an app run ID receives a unique `capture-…` ID. The collector exits nonzero
for an incomplete, failed, cancelled, or unexpected-route run, and whenever collector errors
are recorded. [Collector source](../../scripts/collect-diagnostics.py)

The collector prints the final location under
`research-evidence/phase-0/runs/<route>/<device-log-date>/<run-id>/`.
Check `run.json` for phase, purpose, build, device, route, media volume before and after, status,
step counts, resource release and collector errors. A private hash of the ADB identity
distinguishes same-model phones with different ADB identities. The same phone can appear under a
different hash when its connection identity changes. A mismatch or failed metadata lookup is
visible in the sidecar. Future development phases can be recorded in `--phase` without changing
the established archive hierarchy.

Verify checksums before removing an individual staging directory. Use the archive directory
printed by the collector:

```sh
cd "/absolute/path/to/the/archived/run"
shasum -a 256 -c SHA256SUMS
```

The initial historical files still use the shared archive-root checksum manifest. An archive
collision leaves the existing run intact and the newer staging capture available for investigation.
[Archive catalog and privacy notes](../../research-evidence/phase-0/raw-diagnostic-archive.md)

## Review a post-consolidation run

For each route, compare with its original [Phase 0.6 results](02-controlled-experiments.md)
and [raw baseline](../../research-evidence/phase-0/raw-diagnostic-archive.md#automated-runs).

| Check | How to evaluate |
| --- | --- |
| Run and evidence | Require 20 valid and completed steps, `resources_released=true`, the expected actual route, stable media settings, six usable native snapshots, and no collector errors. Check that PCM_FULL and PCM_HALF precede the three effect cases in the established Depth sequence. |
| Native effect readback | Review `EFFECT_READBACK` for enabled/control status and matching per-channel settings at positive Depth. Check zero input gain, the neutral 0% state, and the existing gain and limiter settings. These describe configuration. |
| PCM half-amplitude control | Expect native RMS and peak at both taps to fall by −6.02 dB, using ±0.2 dB as a same-device screening tolerance. Use generated PCM amplitude for this control. Speaker FFT and waveform metrics, especially 937.5 Hz, are sensitive to 8-bit quantization. |
| Individual-session bass | Compare the same global tap against that experiment's initial Dormant window at 50% and 100%. Expect increasing bass levels and a return near baseline at 0% and Dormant. Use ±0.75 dB around the archived bass aggregate and 93.75 Hz deltas when conditions match, to allow capture and bin variation. Investigate differences larger than that before attributing them to the refactor. |
| Effect ordering and HAL | Inspect the active route's AudioFlinger chain and matching audio policy. Compare effect UUIDs, placements and session type. Align the active HAL stream's 1,000 ms history with Logcat and use settled bins 1–5 seconds into each step. Later snapshots may hold the settled earlier steps. A roughly +4 dB broadband Session 0 change is the reference for this device, with a ±1 dB screening tolerance around the archived route/order result. |
| Capture interpretation | Keep configured parameters, measured digital signal changes and acoustic output distinct. Use the same tap across steady test steps. The individual tap can change with volume delegation, and Session 0 Visualizer placement limits what it can observe. |

These thresholds are regression screening bands for comparable same-device runs. Review
build, route, port attenuation, signal levels, and unrelated playback if the conditions differ.
The [quantization replay](03-android-signal-path.md#8-bit-quantization-reproduction) explains the
speaker reference anomaly.

## Run instrumentation independently

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w com.developersbreach.bassnoir.test/androidx.test.runner.AndroidJUnitRunner
```

With more than one connected device, use `adb -s DEVICE_SERIAL` for each command. Read the
instrumentation summary for test counts and failures, even when the shell command exits zero.
