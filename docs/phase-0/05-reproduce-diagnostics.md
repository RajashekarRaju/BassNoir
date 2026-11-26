# Reproduce the automated diagnostics

## Prepare and collect

1. Install a debuggable build of the feasibility app on a physical Android device. Connect it
   through authorized ADB. Run `adb devices`; if more than one device is connected, use the
   collector’s `--serial` option. Run the commands below from the repository root.
2. Pick one route in Android, either built-in speaker or Bluetooth A2DP earphones. Keep media
   volume and route fixed for the run. Stop unrelated playback so it cannot enter the global
   mix. Record the route, device model, Android API/build and build revision separately when
   available. Use a fresh capture directory for every run.
3. Open the feasibility screen in Dormant with the manual test tone stopped. Allow the Visualizer’s
   audio permission in the debug screen. Start the host collector before pressing **Run all
   diagnostics**. Keep the app in the foreground until the result appears. Route changes or leaving
   the activity can cancel the run. Repeat with a fresh capture directory for the second route.

```sh
umask 077
route=mobile-speaker  # Use bluetooth-earphones for the A2DP run.
capture=$(mktemp -d "/tmp/bassnoir-$route.XXXXXX")
printf '%s\n' "$capture"
python3 scripts/collect-diagnostics.py "$capture"
# With multiple devices:
# python3 scripts/collect-diagnostics.py "$capture" --serial YOUR_ADB_SERIAL
```

Allow about 2–3 minutes per run. The collector writes `bassnoir-diag.log` and asks for
`media.audio_flinger` and `media.audio_policy` when the run reaches 100% Depth in ORIGINAL,
REVERSED and INDIVIDUAL. Stop the collector with Ctrl-C after the run is terminal and the dumps
have completed. Never pass an existing archive directory to the collector. The collector appends
to its Logcat file if the directory is
reused. [Collector source](../../scripts/collect-diagnostics.py)

For Logcat-only capture or targeted native snapshots, the equivalent manual commands are:

```sh
adb logcat -v threadtime -T 1 -s BassNoirDiag:D
adb shell dumpsys -t 4 media.audio_flinger
adb shell dumpsys -t 4 media.audio_policy
```

The app-owned tone uses generated PCM for the amplitude control. A change to Android’s media
volume changes the capture path’s operating level and is a different experiment.

## Verify and interpret

- Check the single run ID in `AUTO_RUN_START` and `AUTO_RUN_COMPLETE`, and verify
  `status="completed" completed_steps=20 resources_released=true`. Review `STEP_END` and
  experiment summaries. Preserve incomplete runs with their status so they can be investigated
  separately.
- Expect six snapshots and a Logcat file for a complete run with the collector. Check for empty
  dumps or collector errors. Match active track, output I/O handle, session IDs, effect
  names/UUIDs, order, and output device. Use the active route's `Hal stream dump` signal power
  history and align it to the Logcat step times. Later snapshots can supply settled histories of
  earlier steps.
- Use `EFFECT_READBACK` for per-channel configuration validation and `CAPTURE_SAMPLE` for raw
  capture metadata, CRC32, or native peak/RMS. Use `EXPERIMENT_RESULT` for scoped dB deltas.
  Compare PCM_HALF with PCM_FULL, and each effect step with the first Dormant step of the same
  experiment. Evaluate measurements within each
  route. [Measurement definitions and results](02-controlled-experiments.md)
- Use the [quantization replay](03-android-signal-path.md#8-bit-quantization-reproduction) to
  verify the archived speaker capture independently of the UI.

## Archive a new run

Use the device log’s calendar date and full `run_id`. The following commands assume the same
shell as the collector invocation, with `capture` and `route` still set. Replace the example
date and UUID with the new run’s values.

```sh
date_of_run=YYYY-MM-DD
run_id=RUN_UUID_FROM_LOG
parent="$PWD/research-evidence/phase-0/runs/$route/$date_of_run"
archive="$parent/$run_id"
mkdir -p "$parent" &&
  mkdir "$archive" &&
  cp "$capture"/* "$archive/" &&
  (cd "$capture" && shasum -a 256 *) > "$parent/$run_id.sha256" &&
  (cd "$archive" && shasum -a 256 -c "$parent/$run_id.sha256")
```

The run directory creation fails if the destination already exists. Keep the original filenames
and bytes, and add the new date, route, run ID and completion status to the private evidence
catalog or the shared research record as appropriate. The archive and its checksum file are
independent of temporary directory cleanup. Follow
the [raw evidence handling notes](../../research-evidence/phase-0/raw-diagnostic-archive.md#privacy-and-retention).
