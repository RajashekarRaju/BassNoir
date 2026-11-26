# Objectives and engine evaluation

The original gate was to verify that bass processing can attach, hold control, change with Depth,
and release cleanly. App-owned playback provides a known session and test signal. External playback
raises separate questions about lawful session discovery, eligibility, ownership and lifetime.
Session 0 explores the device’s output-mix insert path. The probes keep these targets explicit
and avoid silent fallback. [Original Android feasibility gate](../04-android.md) ·
[Controller](../../app/src/main/java/com/developersbreach/bassnoir/feasibility/probe/AudioProbeController.kt)

| Engine             | Approach                                                                                                                                                                                                                   | Evidence and evaluation                                                                                                                                                                                                                                                                                                                                                      |
|--------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| BassBoost          | Native strength in the range 0–1,000, where adjustable. Engine readback can differ from the requested strength.                                                                                                            | In manual tests, app-owned attachment and Depth worked. Session 0 audibly changed Spotify on the tested device and disabling restored the original sound. The tester heard a change even at 0% and reported decreasing perceived loudness as Depth increased. That establishes a reported effect on playback. Selective bass enhancement remains unverified for this engine. |
| Equalizer          | Discover the actual bands, center frequencies and gain limits. Apply up to a requested +6 dB around 20–250 Hz, leave the other bands at neutral while active, and restore the shared preset or band levels where possible. | Implementation is preserved as an independent probe. The archived material contains no comparable controlled Equalizer run. Band layout and gain granularity depend on the device.                                                                                                                                                                                           |
| DynamicsProcessing | Configure per-channel Pre-EQ, input gain and limiter. Keep multiband compression and Post-EQ out of the initial profile.                                                                                                   | Manual tests reported audible bass improvement. Both route logs establish effect readback, a measured bass increase with app-owned session processing, and a broadband HAL power increase with Session 0 processing. The controlled evidence and configurable profile make it the primary candidate for further feasibility work.                                            |

[BassBoost API](https://developer.android.com/reference/android/media/audiofx/BassBoost) ·
[Equalizer API](https://developer.android.com/reference/android/media/audiofx/Equalizer) ·
[DynamicsProcessing API](https://developer.android.com/reference/android/media/audiofx/DynamicsProcessing)

## DynamicsProcessing profile under test

The app requested 0 dB input gain on both channels. Depth scales the following Pre-EQ targets
linearly from zero. Cutoff frequencies and requested gains are configuration parameters.
The measured change at any specific frequency depends on the actual filter response and signal path.

| Cutoff (Hz) | Gain at 100% Depth (dB) |
|------------:|------------------------:|
|          20 |                       0 |
|          65 |                      +6 |
|         130 |                    +4.5 |
|         250 |                    +1.8 |
|         500 |                       0 |
|       2,500 |                       0 |
|      12,000 |                       0 |

At 0% Depth the Pre-EQ and limiter were disabled in the validated configuration. At positive Depth
the limiter was enabled with a configured −1 dB threshold, 10:1 ratio, 1 ms attack, 80 ms release,
0 dB post gain and link group 0. These values describe settings. Limiter action was not measured.
[Probe profile](../../app/src/main/java/com/developersbreach/bassnoir/audio/engine/DynamicsProbeProfile.kt) ·
[Readback and lifecycle](../../app/src/main/java/com/developersbreach/bassnoir/audio/engine/DynamicsProcessingProbe.kt)

## Progression

- **Phase 0–0.3** built the minimal probe, checked app-owned and experimental output-mix attachment,
  and added Equalizer and DynamicsProcessing as independent engines. The archived Phase 0.3 Logcat
  excerpt supports Session 0 attachment, Depth readbacks and release. It contains no route
  annotation or downstream
  capture. [Historical evidence](../../research-evidence/phase-0/raw-diagnostic-archive.md#historical-excerpt)
- **Phase 0.4** used one live spectrum with an averaged Dormant reference. A frozen reference
  compares different musical moments, so it was unsuitable for continuous before/after measurement.
- **Phase 0.5** introduced concurrent individual-session and global-mix Visualizers, separate
  smoothing, and three-second power averages. Early reported testing showed roughly −15.4 dB
  relative bass at both taps from Dormant through 100% Depth, despite audible changes. The early
  manual series was reported in the development conversation and has no standalone raw capture here.
- **Phase 0.6** added native configuration readback, generated PCM controls, waveform analysis,
  native peak/RMS, creation-order and session-placement experiments, and automated collection of
  AudioFlinger and audio policy snapshots. These resolve why the global effect can change downstream
  signal power without appearing in the global
  Visualizer. [Controlled results](02-controlled-experiments.md)
