# Phase 0.7.2.1 · Measurement capability and quiet physical validation

This continues `4225273`, `b69fbc3` and `cde59e1`. The accepted A2DP 20/20 reference regression
remains under its recorded 14/25 conditions; its requested/applied discrepancy and the incomplete
speaker 8/25 run remain intact. Unresolved FFT data is a measurement limitation, not a DSP failure.
The public atomic shared-effect isolation blocker remains open. Production approval is withheld.

## Authorized operating conditions and preflight

The operator separately approved speaker 14/25 for one original Phase 0.6 regression, and quiet
.20-bound fixture PCM at .025/.05 track gains with media indices 8/10, with earphones unworn.
The operator also explicitly approved the Android single-app MediaProjection prompt for the
fixture-only recorder. No near-full-scale or additional higher-level stress playback was approved
or performed. No boosted Spotify, adaptive controller, production capture/notification/service or
subsequent phase is included.

A successful volume-setting command is never accepted as verification. The host gate records fresh
AudioService STREAM_MUSIC state, the AudioPolicy STRATEGY_MEDIA selected device and a separate
media-session volume query. Route, exact applied index and unmuted state must agree before the
optional playback-start tap. Failure aborts initiation. The fixture's quiet scenario independently
checks public expected speaker routing and the authorized applied 8/10 index. Native active-track
routing corroborates the subsequent playback. These checks do not atomically reserve the route or
measure acoustic SPL. Native dumps and after-run volume state remain required.

Initial normal volume-key commands produced applied 12/25 and 13/25 instead of the authorized 14.
Playback remained stopped. An explicit in-app AudioManager request then applied 14; independent
queries agreed before the suite began. The gate itself never sets volume. Later quiet runs request
only the separately authorized 8 or 10 and reverify before each start.

Fixture sources retain the fixed 10-second default or explicitly selected 90-second window and
Activity cleanup. The quiet scenario's signal whitelist excludes all high-amplitude stress signals.
Native >=−3 dBFS positive-Depth stress guard, manual stop, consent withdrawal and observer cleanup
remain enabled. Deadlines and polling stops depend on scheduling and are not real-time limiters.
No live deadline was extended to finish setup or obtain a measurement.

## Speaker reference regression

Run `e4440163-632b-458b-a0d2-46eae1e23e2b`: speaker 14/25 before and after, 20 valid steps,
zero collector errors and resources released. This completes the original suite's meter/cleanup
regression on speaker. The accepted A2DP regression is not repeated or relabelled.

| Within-run observation | Result |
| --- | ---: |
| PCM half minus full, native peak / RMS | −6.040 / −6.014 dB |
| Individual-session 50% / 100% global FFT bass aggregate | +2.750 / +3.845 dB |
| 100% native global peak / RMS versus Dormant | +3.880 / +4.083 dB |
| Returned 0%, native RMS versus Dormant | −0.004 dB |
| Released, native RMS versus Dormant | +0.010 dB |

The native amplitude calibration passes ±.20 dB. The +3.845 dB FFT bass aggregate differs from
historical speaker +3.70 by +.145 dB, within the ±.75 dB screening band. The FFT is now nonzero,
but its full/half aggregate changes by only −4.001 dB and its weak reference bin is inconsistent
with a precise linear calibration. Therefore 20 valid runner steps do not certify accurate
low-level FFT transfer measurements. Native RMS and controlled single tones are used below;
FFT validity and meter calibration remain separate conclusions.

## Bounded public playback-capture investigation

The debug-only non-exported service uses AudioPlaybackCaptureConfiguration with **both** the
signed consenting fixture UID and USAGE_MEDIA filters. RECORD_AUDIO is checked and the operator
approves the system MediaProjection prompt, selecting only Bass Noir Session Fixture. No screen
frames are requested or saved. There is no microphone AudioSource, UID-filter broadening,
privileged capture or protected third-party playback. Android's required temporary projection
foreground notification is confined to debug; it is not a product headroom notification.

The implementation/initial feasibility investigation was bounded to 45 minutes. Each capture has
a fixed 60-second deadline; the source has its separate fixed 90-second deadline. After the tap
proved unsuitable for downstream measurements, no extra formats, routing workarounds or capture
mechanisms were explored. Matched repeats corrected the early fixture-provenance gap using the
independently pulled installed fixture APK. All failed/setup-incomplete attempts are retained.

Verified matched runs:

| Run | Source | Capture ID |
| --- | --- | --- |
| `fe7f1d2e-636b-49c7-be99-1b5b78b3bf80` | Full: left 50 Hz .20; right 1 kHz .020 | `4f11506a-b3e4-490b-84a9-b02b438f8531` |
| `1b05eb16-7b1b-4814-be1b-b89a3a7bbbea` | Half: left 50 Hz .10; right 1 kHz .010 | `41619673-3daf-41ed-aa30-5babe8783201` |

Actual AudioRecord readback: 48,000 Hz, two channels, ENCODING_PCM_FLOAT. Float transport does not
make the PCM16-generated source a 32-bit-resolution source. PCM16/44.1 kHz were selectable
candidates, not verified device capabilities; testing stopped when downstream suitability failed.

Independent one-second sinusoidal projections resolve left 50 Hz / right 1 kHz with approximately
20 dB channel difference and no wrong-channel fundamental above −100 dBFS in this deterministic
analysis. This verifies channel identity for this control, not arbitrary multichannel processing.
Full amplitudes are −13.9797 / −33.9790 dBFS; half amplitudes −20.0002 / −39.9950 dBFS. The changes
are −6.0205 / −6.0159 dB, passing ±.20 dB. These are sinusoidal component amplitudes, not true peaks.

During overlapping neutral → reference 100% → neutral → release, captured tone amplitudes remain
unchanged. The downstream native mix RMS/peak responds to the effect and restores afterward.
An earlier successful overlap independently showed native peak changing −90.30 → −84.28 →
−90.30 dBFS while captured samples stayed unchanged. The capture also reproduces the source's
unattenuated amplitudes despite the primary track/media attenuation. **On this Pixel path, this
tap is upstream of the observed session processing and combined output attenuation; it is
unsuitable for downstream limiter, transient or stereo-linking validation.** This is a measured
Pixel finding, not a universal Android capture-placement guarantee. The exact internal tap and
individual delegated gain positions are not exposed by this experiment.

Matched captures delivered 2,384,896 / 2,383,872 frames over about 49.849 / 49.765 seconds and
terminated on observation shutdown. Maximum data-read gaps were 40.856 / 40.742 ms. Empty
nonblocking polls are recorded, not treated as zero-valued samples. AudioRecord timestamps
succeeded in the recorded reads. Buffer-delivery gaps do not by themselves establish lost source
samples. First-data availability is roughly a tenth of a second after recorder start; it is not a
source-to-output latency measurement. Periodic sustained tones, no synchronized source marker and
different elapsed/monotonic clock domains prevent a verified end-to-end latency estimate.

UID/usage exclusion is configured through the supported public API. A separate unrelated-UID
challenge was not performed; experimental exclusion of unrelated audio is unverified. Captured
fixture identity alone does not prove that exclusion. Do not broaden filters to obtain a signal.

Deadline and fixture-run panel-disposal cleanup were physically exercised; terminal projection
state was null and AudioRecord release was logged. The latter invokes the same service-destruction
path used by observation shutdown and logs observation_shutdown; the explicit Stop observation
control was not separately exercised while this recorder was active. A fixture-deadline/consent-loss run retained an AudioRecord
read −2 termination error followed by release. Projection withdrawal has a registered stop callback
but was not independently exercised through the system UI. This remains a lifecycle verification
limit, not a claim of complete capture certification.

Official contracts: [Android playback capture](https://developer.android.com/media/platform/av-capture),
[projection foreground-service requirements](https://developer.android.com/develop/background-work/services/fgs/service-types#media-projection).

## Quiet gain placement

Four independently archived 50 Hz, .20-bound stereo runs compare both gain settings at both
approved speaker indices. Before/after native dumps corroborate one active fixture track, its
client gains, media port gain and the neutral effect chain. No other target insert is accepted.

| Speaker index | Track gain | Disabled native RMS | Neutral enabled | Released |
| --- | ---: | ---: | ---: | ---: |
| 8 | .025 | −85.03 dBFS | −85.04 | −85.03 |
| 8 | .05 | −79.01 dBFS | −79.02 | −79.01 |
| 10 | .025 | −81.03 dBFS | −81.04 | −81.03 |
| 10 | .05 | −75.01 dBFS | −75.02 | −75.01 |

Doubling track gain gives +6.02 dB at either media index; media 8→10 gives +4.00 dB at either
track gain. All neutral/release changes are within .01 dB and the declared ±.20 dB tolerance.
Native track client L/R fields round to −32 / −26 dB; media port gain is −36 / −32 dB. Their
reported total G is −68, −62, −64 or −58 dB before and after neutral attachment. These fields
are context, not an intra-engine detector trace.

The known generated sine RMS (.14142087, approximately −16.99 dBFS), exact track attenuation
and native port-gain context predict the observed downstream RMS. This calibrates the aggregate
RMS instrument under these conditions even when the FFT is below resolution. Native peak values
are strongly quantized at these levels; a 1 mB display increment is not effective sample resolution.

These experiments verify downstream gain ratios and neutral continuity. They do **not** locate
track or media gain relative to the Pixel limiter detector. AOSP delegated-volume source analysis
remains source-derived evidence; successful parameter readback and downstream gain products cannot
prove detector input. No near-full-scale source was passed off as a verified full-scale limiter input.

## Three-profile steady-state comparison

The finite protocol uses identical 48 kHz PCM16 signals, full .20-bound source scale, track .05,
speaker 10/25, clean preflight and requested sequence Dormant → 0 → 50 → 100 → 50 → 0 → release.
Every stage settles for at least three seconds and records a checkpoint after a roughly six-second
measurement interval. All source playback retains its 90-second deadline. Three independent repeats
per profile and signal are required. Single 50 Hz and 1 kHz controls establish frequency transfer;
the quiet .10 + .10 bass/mid composite separately measures overall RMS. No near-full-scale control
is included. NEAR_FULL_MID remains the future high-peak, low-bass-content control; 80 Hz is bass.

Analysis verifies the original archive checksums, installed app hash, fixed route/volume, current
measurement revision, fresh successful native readings, stable RMS windows and both native channel
configuration readbacks. It rejects unavailable/stale/unstable data and concurrent playback during
a measurement window. The last three seconds of logged readings must contain at least two fresh
readings spanning one second; RMS span must be <=.20 dB. Reads may share native history and are not
unique PCM sample populations. Frequency claims require the independently known single-tone source.

Results are appended after the finite repeat set completes. No profile recommendation, transient
ceiling, limiter-performance, acoustic distortion or perceptual-benefit claim follows from a quiet
steady-state result.
