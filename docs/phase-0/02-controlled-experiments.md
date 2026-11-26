# Controlled experiments and results

## Setup

Both automated runs completed 20 valid steps, reported releasing resources, and produced one
Logcat file and six native snapshots each. Bluetooth A2DP completed in 123.634 seconds and built-in
speaker in 123.568 seconds. Both were recorded on 26 November 2026. At the sampled 100% step the
AudioFlinger track row recorded 0 dB port volume for Bluetooth and −20 dB for the speaker.
The two route captures therefore represent different operating
levels. [Run and file index](../../research-evidence/phase-0/raw-diagnostic-archive.md)

The source was the app-owned, mono PCM16 static AudioTrack at 48 kHz. Its repeating 1,024-sample
period contained tones at 46.875, 93.750, 187.500 and 937.500 Hz with peak amplitudes of 0.08, 0.09,
0.06 and 0.03 of full scale respectively before the track and route gain. The last frequency is the
reference. Both Visualizers reported 1,024-sample captures at 48 kHz in AS_PLAYED mode.
The 20–250 Hz metric covers bins at 46.875, 93.750, 140.625, 187.500 and 234.375 Hz. Three of
these bins have intentionally generated bass tones. The graph uses separate temporal smoothing;
reported comparisons use valid measurement windows and average power before converting to dB.
[Tone generator](../../app/src/main/java/com/developersbreach/bassnoir/feasibility/probe/ProbeTestTone.kt) ·
[FFT and bin mapping](../../app/src/main/java/com/developersbreach/bassnoir/feasibility/visualization/ProbeSpectrum.kt) ·
[Measurement window](../../app/src/main/java/com/developersbreach/bassnoir/feasibility/diagnostics/BassMeasurementWindow.kt)

| Experiment | Control and treatment                                                                                                                                                            |
|------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| PCM_FULL   | Full generated PCM, effect disabled, both Visualizers.                                                                                                                           |
| PCM_HALF   | Half generated PCM, effect disabled, both Visualizers. Device volume was held fixed. Expected change −6.021 dB.                                                                  |
| ORIGINAL   | App-owned session and Session 0 Visualizers opened before Session 0 DynamicsProcessing.                                                                                          |
| REVERSED   | At first activation, close the Session 0 Visualizer, attach and enable Session 0 DynamicsProcessing, then reopen the Session 0 Visualizer. The individual Visualizer stays open. |
| INDIVIDUAL | DynamicsProcessing placed on the app-owned positive session ID with both Visualizers active.                                                                                     |

Each PCM control takes one six-second step. The remaining cases each take six steps in order:
Dormant → Awakened 0% → 50% → 100% → 0% → Dormant. The runner verifies both taps, the route,
the current measurement revision, and the effect’s attachment, enabled state and control as
applicable. Readback at nonzero Depth logs both channels against requested input gain, Pre-EQ,
bands and limiter settings. Readback validates configuration, while the audio measurements test
the
response. [Runner](../../app/src/main/java/com/developersbreach/bassnoir/feasibility/diagnostics/AutomatedDiagnostics.kt) ·
[Effect validation](../../app/src/main/java/com/developersbreach/bassnoir/audio/engine/DynamicsProcessingProbe.kt)

## Device-verified PCM control

Values are half amplitude minus full amplitude, in dB. Paired entries mean individual / global.
The native peak/RMS result validates the actual capture pipeline at both taps. Native peak/RMS is
broadband.

| Measurement                 |  Bluetooth A2DP |         Speaker |
|-----------------------------|----------------:|----------------:|
| Native RMS                  | −5.997 / −5.997 | −6.033 / −6.033 |
| Native peak                 | −6.020 / −6.020 | −6.040 / −6.040 |
| Waveform-derived RMS        | −6.017 / −6.017 | −4.733 / −4.733 |
| Waveform-derived peak       | −6.021 / −6.021 | −6.021 / −6.021 |
| Native FFT bass aggregate   | −6.018 / −5.987 | −4.546 / −4.904 |
| Waveform-derived 93.750 Hz  | −6.000 / −6.000 | −6.087 / −6.087 |
| Native FFT 937.500 Hz       | −6.495 / −6.230 | +2.969 / +3.768 |
| Waveform-derived 937.500 Hz | −6.249 / −6.249 | +2.427 / +2.427 |

The weak reference appears to increase on the speaker while input amplitude is halved. The replay
matches the device’s waveform checksums and explains this
discrepancy. [Quantization reproduction](03-android-signal-path.md#8-bit-quantization-reproduction)

## Device-verified Depth measurements

Global tap native FFT bass deltas in relative dB, against the first Dormant step of the **same**
experiment. The table reports step results. It does not subtract the two live traces.

| Case and route         | Awakened 0% |    50% |   100% | Back at 0% | Back to Dormant |
|------------------------|------------:|-------:|-------:|-----------:|----------------:|
| ORIGINAL · Bluetooth   |      +0.012 | −0.007 | +0.001 |      0.000 |          −0.012 |
| ORIGINAL · speaker     |      −0.137 | +0.037 | +0.155 |     −0.016 |          +0.129 |
| REVERSED · Bluetooth   |      −0.002 | −0.003 | −0.012 |     −0.003 |          −0.005 |
| REVERSED · speaker     |      −0.192 | +0.012 | −0.028 |     −0.057 |          +0.068 |
| INDIVIDUAL · Bluetooth |      −0.016 | +1.975 | +4.195 |     −0.029 |          +0.013 |
| INDIVIDUAL · speaker   |      −0.164 | +2.200 | +4.320 |     +0.132 |          +0.080 |

For INDIVIDUAL at 100% Depth the global FFT gives:

| Frequency  | Bluetooth A2DP |   Speaker |
|------------|---------------:|----------:|
| 46.875 Hz  |      +3.485 dB | +3.931 dB |
| 93.750 Hz  |      +5.220 dB | +5.314 dB |
| 187.500 Hz |      +2.428 dB | +2.380 dB |
| 937.500 Hz |      −0.049 dB | +5.597 dB |

At the same step, waveform-derived 93.750 Hz rose +5.242 dB on Bluetooth and +5.104 dB on
speaker. Global native RMS rose +4.097 and +4.067 dB respectively. The waveform-derived
937.500 Hz changes were −0.065 and +4.332 dB. The speaker reference already failed the
effect-disabled PCM control, so its apparent rise falls outside the verified frequency-response
findings. The three intentional bass tones, especially 93.750 Hz, provide stronger spectral
evidence. [Run log landmarks](../../research-evidence/phase-0/raw-diagnostic-archive.md#automated-runs)

## Device-verified Session 0 HAL stream power

The AudioFlinger dumps place both Session 0 Visualizers before Session 0 DynamicsProcessing even
when initialization was reversed. The global tap's near-zero deltas are consistent with that
placement. The downstream HAL stream’s digital signal-power history changes at 100% Depth.

| Route and order      | Dormant HAL level | HAL level at 100% |                Change |
|----------------------|------------------:|------------------:|----------------------:|
| Bluetooth · original |          −20.2 dB | −16.1 to −16.2 dB |         about +4.1 dB |
| Bluetooth · reversed |          −20.2 dB |          −15.9 dB |         about +4.3 dB |
| Speaker · original   |          −40.2 dB |          −35.9 dB |         about +4.3 dB |
| Speaker · reversed   |          −40.2 dB | −36.2 to −36.1 dB | about +4.0 to +4.1 dB |

These values come from the active output thread’s 1,000 ms HAL history in the later INDIVIDUAL dump
for each route. Correlate timestamps with the ORIGINAL and REVERSED `STEP_START` events and use
entries 1–5 seconds into each step to avoid transitions. The snapshots triggered at the 100% step
can precede a fully settled history for that step. This metric is broadband digital power on the
tested route with the controlled tone. It gives no frequency-resolved downstream spectrum or
acoustic output level. The difference between original and reversed values is not evidence that
the insert order changed. [Native chain details](03-android-signal-path.md#native-ordering) ·
[Archive landmarks](../../research-evidence/phase-0/raw-diagnostic-archive.md#automated-runs)
