# Phase 0.7.2.1 · Headroom and limiter investigation

Review corrections and continuation: [physical validation](physical-headroom-validation.md).
The corrected signal names, amplitude handling, window budgets and safeguard scopes in that
record supersede the first tooling revision's corresponding descriptions below.

## Decision and evidence status

Phase 0.7.2 is closed as a successful attachment feasibility experiment, with production
approval withheld. Preserve baseline `8e9c367`, the +3.70 dB speaker / +4.43 dB A2DP fixture
results and the unchanged DynamicsProbeProfile as historical evidence.

The initial host checkpoint completed archived-data reproduction, bounded source analysis and
experimental tooling without a physical device. Subsequent Pixel measurements and the current
validation status are recorded in [physical validation](physical-headroom-validation.md). Emulator
integration tests remain distinct from physical measurements. Limiter/transient validation and
production approval remain incomplete. No experimental profile is recommended for production.
The review gate remains closed. No boosted Spotify run, adaptive loop, notifications, production
service or Phase 0.7.3 implementation is authorized by these findings.

## Experimental design and boundaries

The engine keeps its original profile and reference write path. A generic optional gain function
and phased native writer support the debug external fixture composition root. The debug
attachment StateFlow owns the selected profile; it is locked during a run. Spotify authorization
forces REFERENCE. Release has no profile selector or experimental profile definitions.
The existing Binder/signature/nonce/generation consent checks and native isolation attestation
remain required. There is no automatic attachment or Session 0 effect fallback.

Order: reproduce archive → analyze source → add independent profiles and ordered writes →
add bounded signals → separate meter polling → host/framework regression → physical experiments.
Rollback: leave the selector on REFERENCE; remove the optional hook and debug candidates to
return to the reference parameter path. Capture frequency is an independent change.
These lab controls are documented deviations from the product artwork, not product UI.

## Reproduced Spotify findings

See [Spotify results](spotify-attachment.md) for checkpoint samples and maximum-reading table.
Run from the repository root:

```sh
python3 -B scripts/analyze-native-peaks.py research-evidence/phase-0/runs/bluetooth-earphones/2026-11-27/a171be61-c9c4-47c6-b15a-59e004f0f8d5
```

The script checks every archive-manifest entry before analysis and groups successful global
native readings by measurement revision. The log SHA-256 is
`d5b5472e4a71723395c7c1cca78cc35cfcaa38ba1d6276be1723e0b2d1b03686`.
The maxima are −0.11, −0.12, +1.75, +3.28, +1.48 and −0.34 dBFS in state order.
Counts are 77, 37, 16, 19, 19 and 18; over-scale counts are 0, 0, 16, 19, 1 and 0.
These count API readings, potentially overlapping native history, not unique over-scale samples.
They are neither true-peak measurements nor independently verified audible clipping.

The neutral write was logged at `1795762127795` ms. The +1.48 reading followed at
`1795762128164` ms; the next reading at `1795762129176` ms was −0.25 dBFS.
Only the first returned-to-zero reading was positive. History carry-over is plausible because
the reference Visualizer stores a ring of per-process-buffer statistics and reads its maximum
without clearing that ring. No raw sample timestamps, device implementation trace or synchronized
post-effect capture proves that explanation. Transient reconstruction, timing and unrelated mix
audio remain alternatives. Retain lossless playback with Spotify normalization and EQ disabled
for any later approved repeat. No protected playback audio was extracted.

## Android contract versus AOSP versus Pixel

The public [Limiter API](https://developer.android.com/reference/android/media/audiofx/DynamicsProcessing.Limiter)
describes a compressor threshold in dBFS, attack/release, ratio, post gain and linked groups.
It does not specify a guaranteed sample-peak/true-peak ceiling, sample lookahead, overshoot bound
or atomic multichannel parameter transaction. Readback proves requested settings, not limiting.

Source review used frameworks/av revision `e2f098935447ca4945946de5cb69db843fe3f003`
and frameworks/base revision `1cdfff555f4a21f71ccc978290e2e212e2f8b168`. Retrieved source
bytes, revision metadata and hashes are retained in the private offline-analysis archive.
These are AOSP reference sources, not the Pixel's exact vendor binary/build source.

| Stage | Reference implementation finding | Implication / limit |
| --- | --- | --- |
| Input gain and Pre-EQ | DPFrequency combines input attenuation with per-bin EQ factors after the forward FFT. Band cutoffs map to bins. | Configured band gain is not a measured narrow-frequency transfer function. |
| Frequency processing | Windowed FFT, Pre-EQ, optional MBC/Post-EQ, limiter, IFFT and windowed overlap-add. | Reconstructed peaks depend on phase, crest factor, window and adjacent blocks. |
| Limiter detector | Square magnitudes summed across frequency bins, normalized to an RMS-like block energy estimate. | It does not examine the largest reconstructed output sample. |
| Attack/release | Envelope uses exponential smoothing with time constants and the block update rate. | A 1 ms setting is not a 1 ms sample-domain reaction guarantee. |
| Ratio | Above threshold T, gain reduction is `(1/R - 1) * (envelopeDb - T)`. | Finite 10:1 leaves the steady envelope above T; crest factor remains. |
| Linking | The minimum gain factor in a link group is applied to its channels. | A hot channel can attenuate its quieter partner; stereo behavior needs measurement. |
| Reconstruction | Gain and delegated output volume applied before IFFT; overlap tails added afterward. No final sample clamp in this path. | Neither −1 dB threshold nor −6 dB input compensation proves clipping prevention. |
| Blocks | Legacy and AIDL contexts round preferred duration to next power of two, with half overlap; DSP bounds 8–16384 samples. | Default Java preference 10 ms at 48 kHz implies 512 samples / 256 hop (~5.33 ms) in this reference. Actual device buffering/latency unverified. |
| Volume | Legacy stores framework volume as channel output gain; AIDL setVolumeStereo sets output gain and reports unity. | Mixer volume can move downstream of an upstream measurement tap. Input attenuation is separate. |

Sources: [DPFrequency](https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/dynamicsproc/dsp/DPFrequency.cpp),
[legacy effect](https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/dynamicsproc/EffectDynamicsProcessing.cpp),
[AIDL context](https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/dynamicsproc/aidl/DynamicsProcessingContext.cpp),
[Java configuration](https://android.googlesource.com/platform/frameworks/base/+/1cdfff555f4a21f71ccc978290e2e212e2f8b168/media/java/android/media/audiofx/DynamicsProcessing.java).

A hypothetical settled envelope at +6 dB with T=−1 and R=10 has compressed envelope
−0.3 dB before post gain; reconstructed sample peaks can exceed it. This illustrates the formula,
not a simulation or prediction of the Pixel result. Energy detection, finite ratio, envelope lag,
crest factor, overlap-add, separate parameter writes and downstream summation are plausible
sources of over-scale readings. Their individual contributions on Pixel remain unresolved.

Pixel evidence establishes enabled/control/readback on both channels, the observed insert ordering
and the over-scale mix values. The matching UUID does not prove that Pixel runs these exact
sources, transport, block size or coefficients. Vendor implementation details and final DAC/codec
behavior were unavailable. Acoustic distortion, true peaks and limiter gain reduction are unverified.

## Gain-staging candidates and transitions

| Debug candidate | Input dB at 0 / 50 / 100% | Nominal strongest EQ plus input at 100% | Device result |
| --- | --- | --- | --- |
| REFERENCE | 0 / 0 / 0 | +6 dB | Quiet 50 Hz +3.69 dB at 100%; historical Spotify over-scale readings |
| PARTIAL_MINUS_3 | 0 / −1.5 / −3 | +3 dB | Quiet 50 Hz +.69 dB at 100%; limiter ceiling unverified |
| FULL_MINUS_6 | 0 / −3 / −6 | 0 dB | Quiet 50 Hz −2.31 dB at 100%; limiter ceiling unverified |

The nominal column is configuration arithmetic, not a measured transfer function. The device
column includes the [controlled quiet Pixel results](measurement-capability.md); all three
profiles retain +3.70 dB relative 50 Hz versus 1 kHz emphasis at 100%. In a linear region,
compensation should preserve relative bass-to-mid emphasis while lowering overall level and
absolute bass gain compared with REFERENCE. Limiter action can change those relationships.
Full compensation may offer relative emphasis without absolute bass amplification; it may
reduce loudness/clarity or demand a user volume increase. Subjective benefit needs level-matched
listening. No extra profile or default replacement is justified by measurements yet.

Experimental positive-to-positive transitions update input gain at every requested Depth.
When attenuation increases, write/read back gain on all channels before enabling limiter and
raising EQ. When attenuation decreases, reduce EQ on all channels before recovering gain and
changing limiter state. Each phase logs both native channels; final readback uses the existing
configuration discrepancy check. At 0%, EQ gains/input gain are zero and EQ/limiter disabled.
A write failure follows the existing failed-effect cleanup. Restoration/release code is preserved.

Native writes remain separate. A channel, band, stage or block may update before another;
readback cannot prove synchronized DSP application. No ramp or continuous controller is added.
Intermediate readbacks, update timestamps, transition sweeps and listening must evaluate clicks,
pumping, brief stereo imbalance and smoothing. The historical reference update path is unchanged.

## Deterministic controlled signals

The original Phase 0.6 generator, mono format and full/half suite are retained. Fixture scenarios
reset to that original signal. New signals are 48 kHz, one-second, interleaved stereo PCM16;
integer frequencies repeat exactly. Sum of absolute tone weights is at most one and the generator
checks amplitude before PCM quantization, preventing input wrap/clipping. Quantization error is
at most half a PCM16 code. PCM bound is not an intersample true-peak bound.

| Signal | Tone components Hz:weight | Bound, full scale | Envelope/channel distinction |
| --- | --- | ---: | --- |
| BASS_50 / MID_1000 | 50:1 / 1000:1 | 0.20 | Sustained |
| MULTITONE | 50:.4, 125:.3, 1000:.3 | 0.80 | Sustained |
| NEAR_FULL_MID | 1000:1 | 0.98 | High peak, low bass content |
| SUB_BASS_25_HIGH_PEAK / LOW_BASS_HIGH_PEAK | 25:1 / 80:1 | 0.98 | Both bass controls |
| QUIET_UNEQUAL_STEREO | Left 50:1; right 1000:.1 | .20 left / .020 right | Quiet channel-fidelity control |
| QUIET_BASS_MID | 50:.5, 1000:.5 | .20 | Quiet overall-level control |
| BASS_HEADROOM / BASS_NEAR_FULL | 50:.6, 100:.4 | 0.20 / 0.98 | Same bass distribution, different headroom |
| TRANSIENT_BURST | 50:.6, 1000:.4 | 0.98 | 480-frame Hann bursts every 12000 frames |
| SUSTAINED_BASS | 50:1 | 0.80 | Sustained |
| UNEQUAL_STEREO | Left 50:1; right 1000:.1 | 0.98 left / .098 right | ~20 dB channel RMS difference |

Bounds need not be attained by a multitone. The default stress window is ten seconds; the
explicit DEPTH_SEQUENCE window has a fixed 90-second deadline. Track gain is restricted to .025
or .05 (−32.04 / −26.02 dB), recorded separately from PCM amplitude. Stop and restart to select
a signal or amplitude. See the reviewed physical protocol for the run budget and applied-level gate. Keep route volume conservative and verify actual delegated volume;
this initial safety level may prevent downstream limiter activation. Do not interpret a low-volume
no-overrun result as validation at unity gain. Track-gain escalation and a matched limiter-off
comparison are not exposed in this first tool revision: they require a bounded controlled plan
and verified observation point. No additional capture permission was introduced.

## Measurement changes and limitations

The native peak/RMS API is now polled on the existing approximately 65 ms capture loop,
independently of FFT decode validity and the one-second detailed log cadence. The emergency
callback is invoked on every successful native poll. FFT failures no longer close the meter.
The existing current-revision, positive-Depth Spotify stop at peak >=0 dBFS remains intact.
It is a polling stop, not a real-time limiter; scheduler delays, unavailable reads, old native
history and peaks between observations prevent guarantees. Fixture stress reproduction is bounded
and retains manual abort; it is not an unrestricted third-party music experiment.

Logs add per-revision maximum peak, over-scale reading count, valid/unavailable counts, maximum
poll gap, FFT availability, API call duration, 1 mB reported resolution and unknown native history.
Peak/RMS values are broadband; FFT/waveform frequency energy remains the existing three-second
window with its 8-bit quantization limitations. A gap is not silently a valid zero. Aggregates reset
on revision changes. Host freshness tests reject old revisions, absent samples and expired readings;
application revision changes do not flush the native ring.

AOSP [VisualizerContext](https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/visualizer/aidl/VisualizerContext.cpp)
and [header](https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/visualizer/aidl/VisualizerContext.h)
use 25 process-buffer statistics, maximum peak and averaged squared RMS. The 2000 ms discard
constant concerns time since processing last updated, not a universal two-second rolling window.
Duration depends on buffer sizes. Polling more frequently can repeatedly read the same history.
The uint16 peak conversion also limits useful over-scale range; do not treat it as an unlimited
float recorder. API call time measures access latency, not end-to-end audio/history latency.

A session Visualizer is available but was upstream of DynamicsProcessing on the tested Pixel.
The global tap was downstream of positive-session processing and can include unrelated audio.
Neither supplies high-resolution, timestamped, per-channel post-effect samples. PCM16 source
samples are known exactly; they are not measurements of processed output.

For the cooperating fixture only, public AudioPlaybackCapture with AudioRecord could support
higher-resolution PCM, subject to MediaProjection consent, RECORD_AUDIO, matching UID/usage,
same-user capture policy and supported format. Its tap position, channel fidelity and processing
visibility must first be proven. See [Android playback capture](https://developer.android.com/media/platform/av-capture).
The initial host checkpoint implemented no capture path. The subsequent debug-only, fixture-filtered
public capture investigation and its verified placement limitations are recorded in
[measurement capability](measurement-capability.md). No protected Spotify audio was intercepted. True peaks require oversampled reconstruction; perceived loudness needs an
appropriate loudness analysis; acoustic distortion requires calibrated downstream measurements.

## Predeclared physical protocol and acceptance criteria

Use the separate-UID consenting fixture, visible lab, clean native chain and existing collector.
Collect each profile/signal combination in a new run at identical route/media/track gains. Retain
native preflight immediately before construction and every failure/incomplete attempt. Record
revision, installed APK hashes, Pixel build, route/volume, signal/channel/envelope specification,
profile, requested Depth, native configuration, meter availability, gaps, frequency bins and notes.
Start at conservative volume. Do not increase output for a limiter test without checking listening
safety and whether framework volume moves downstream of the limiter.

1. Calibrate unprocessed full/half PCM: expect −6.02 ±0.20 dB native peak/RMS at a fixed tap.
2. Require all channels' input/band/limiter readbacks within the existing tolerances (gain .05 dB,
   cutoff .5 Hz, limiter timing .1 ms, ratio .05). Any discrepancy invalidates the comparison.
3. Repeat quiet sustained tones three times per profile at 0→50→100→50→0→release. Settle at
   least three seconds and establish native-history washout separately. Screen neutral/release
   return within ±0.20 dB native RMS/peak and ±0.75 dB resolved spectral deltas.
4. Record absolute bass delta and bass-minus-mid delta against the same signal's unprocessed
   baseline. Reject frequency claims when a component is below resolution. Fixed volume comparison
   and level-matched listening answer different questions; preserve both if performed.
5. Near-full-scale, multitone, burst and unequal-stereo cases require a proven downstream meter.
   Predeclare no observed peak >=0 dBFS as a screening condition, not proof of clipping-free
   output. A true sample ceiling/overshoot claim requires continuous higher-resolution samples,
   synchronized timing and a stated uncertainty bound. Current polling cannot satisfy that claim.
6. Assess attack/release, hot-channel linking and transition artifacts. Compare limiter on/off
   only under matched attenuation in an approved controlled setup with conservative output.
   Keep the emergency stop enabled. Preserve unsuccessful runs.
7. Repeat on speaker and A2DP; verify playback continuity and target-chain removal after release.
   If shared reference processing changes, rerun all original Phase 0.6 cases on physical routes.

The initial host checkpoint supplied no physical validation. Subsequent reference regressions,
quiet-signal measurements and remaining limiter/transition limitations are recorded in
[physical validation](physical-headroom-validation.md) and [measurement capability](measurement-capability.md).
The original reference DSP profile remains unchanged.

## Adaptive bass hypothesis

Available evidence is insufficient for a trustworthy continuous controller. The target-session
tap may be upstream, the downstream global tap is contaminated by unrelated audio, history is
retained and its duration is unknown, polling is delayed and writes are not atomic. Feedback from
downstream attenuation could repeatedly restore then remove boost, causing oscillation, pumping
or volume fluctuations. Future experiments need open-loop parameter latency and step-response
measurements before choosing controller stability margins, hysteresis, dwell times or ramps.

Requested Depth remains a preference; effective Depth would need independent verified processing
state. Future full/reduced/suspended/measurement-unavailable/session-unavailable states must not
infer that a song has “enough bass.” No effective-depth controller or song classifier exists here.
“Bass enhancement limited to maintain audio clarity” is reserved for a verified decision.
Phase 0.7.2.2 remains conditional on research review, physical evidence and architecture resolution.

## Verification and evidence

See [verification record](headroom-verification.md) for exact commands, test results, archive
checksums, APK provenance and implementation commits. See the separate
[ownership risk assessment](session-ownership-risk.md) before any production decision.
