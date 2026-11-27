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
per profile and signal were planned. Single 50 Hz and 1 kHz controls establish frequency transfer;
the quiet .10 + .10 bass/mid composite was intended to measure overall RMS separately. No near-full-scale control
is included. NEAR_FULL_MID remains the future high-peak, low-bass-content control; 80 Hz is bass.

Analysis verifies the original archive checksums, installed app hash, fixed route/volume, current
measurement revision, fresh successful native readings, stable RMS windows and both native channel
configuration readbacks. It rejects unavailable/stale/unstable data and concurrent playback during
a measurement window. The last three seconds of logged readings must contain at least two fresh
readings spanning one second; RMS span must be <=.20 dB. Reads may share native history and are not
unique PCM sample populations. Frequency claims require the independently known single-tone source.

### Verified single-tone results

All six profile/single-tone groups have three valid independent repeats: 18 runs, 126 checkpoints,
361 fresh logged native readings in the accepted analysis windows and zero invalid readings in
those windows. RMS deltas repeat to the logged .01 dB precision, inside the declared ±.20 dB band.
That repeatability is not .01 dB absolute instrument accuracy. Both channels read back the expected
configuration at every enabled checkpoint. Baseline RMS is −75.01 dBFS for both controls.

| Profile | 50%: 50 Hz / 1 kHz absolute gain | 100%: 50 Hz / 1 kHz absolute gain | Relative bass emphasis at 100% |
| --- | ---: | ---: | ---: |
| REFERENCE | +1.71 / −.01 dB | +3.69 / −.01 dB | +3.70 dB |
| PARTIAL_MINUS_3 | +.21 / −1.51 dB | +.69 / −3.01 dB | +3.70 dB |
| FULL_MINUS_6 | −1.29 / −3.01 dB | −2.31 / −6.01 dB | +3.70 dB |

Absolute gain is each tone's settled global RMS change from its own disabled baseline, under the
recorded controlled conditions and playback checks. Relative emphasis is the 50 Hz change minus
the 1 kHz change across matched runs; it is +1.72 dB at 50% for all profiles. These are measured transfer
points, not a full frequency-response curve or subjective bass/loudness assessment.

| Profile | 100% tone | Native RMS | Maximum logged native peak in accepted 100% windows |
| --- | --- | ---: | ---: |
| REFERENCE | 50 Hz | −71.32 dBFS | −68.72 dBFS |
| REFERENCE | 1 kHz | −75.02 | −72.24 |
| PARTIAL_MINUS_3 | 50 Hz | −74.32 | −72.24 |
| PARTIAL_MINUS_3 | 1 kHz | −78.02 | −76.32 |
| FULL_MINUS_6 | 50 Hz | −77.32 | −74.74 |
| FULL_MINUS_6 | 1 kHz | −81.02 | −78.26 |

Native peak is especially quantized here. These maxima are API readings with unknown retained
history, not reconstructed sample maxima or true peaks. Accepted profile runs recorded zero
over-scale API readings. Per-revision peak/RMS counts and summaries remain in each raw log;
absence of over-scale readings in quiet tests does not certify clipping-free processing.
Maximum recorded native poll gaps in these runs are 82–94 ms; logged analysis readings are about
one second apart. FFT data remains below resolution in the accepted single-tone windows.

Both ascending and descending 50% checkpoints match; enabled neutral is −.01 dB and release is
.00 dB relative to baseline for every accepted run. Native dumps show the insert removed while the
same fixture track continues. This verifies settled restoration and release continuity. Ordered
parameter writes/readbacks and host action times are retained, but their timestamps do not locate
the first affected sample. No downstream PCM evidence verifies transition overshoot, stereo-linked
gain reduction, clicks or smoothing.

Full compensation retains relative emphasis while **reducing absolute bass output** at this
operating point. Partial compensation retains a small absolute bass increase. All compensation
reduces midrange and tone RMS relative to the reference. Mixed-program overall RMS and perceived
loudness/clarity are separate questions. No profile is recommended: these quiet results do not
challenge a calibrated limiter input, verify a limiter ceiling or establish perceptual benefit.

### Retained failures and physical stop

Two single-tone attempts were excluded and replaced once each under unchanged approved conditions:
`19741588-1122-4dad-bf9e-0bd85baf1fd6` completed in the app but missed its first 50% change (the
checkpoint remained 0%); `5b12d505-1c40-4541-bd33-4e3fe4cd7875` had concurrent notification playback
at the start of a neutral measurement window. Sequence validation now rejects a completed run that
misses a requested state; isolation validation considers prior active-playback state as well as
changes within the window. Neither archive was rewritten or counted as a successful comparison.

The first composite attempt, `9fcb2dfc-39d8-4ae0-8798-243765d24927`, was cancelled after three
checkpoints. Notification usage appeared alongside the fixture at `1795773895999` ms. At
`1795773896305` ms the preserved global headroom guard invalidated the run at −.44 dBFS and
released the effect and global meter. This is a global observation correlated with unrelated audio;
it is not evidence of a fixture limiter failure. The fixture's playback was then explicitly stopped.
No guard was disabled and no level was raised. No further composite playback was attempted.

The planned three-by-three composite comparison is **incomplete**, so no measured composite
loudness/overall-RMS comparison is reported. Physical research stopped for review rather than
retrying through recurring contamination. The supported PCM tap cannot resolve the downstream
ambiguity. Higher-amplitude, near-full-scale, matched limiter-on/off, transient and stereo-linkage
validation remain unperformed. Listening observations and acoustic distortion are unverified.

## Implications for later adaptive research

Fixture-only PCM attribution is possible with consent in this debug setup, but this tap does not
observe the enhanced output. Global native RMS observes a mix response and can include unrelated
audio; it cannot attribute that response to an ordinary third-party session. Its retained history,
polling gaps and end-to-end delay remain insufficiently characterized for feedback control.
Steady settled checkpoints cannot establish parameter-update latency, transition smoothness,
pumping or feedback stability. Requested Depth and verified settled configuration can be recorded
separately, but no effective-Depth controller or user-facing decision has been implemented.

These results support further measurement review only. They do not establish a compliant,
session-attributable downstream instrument for production adaptive enhancement. The separate
[public atomic shared-effect isolation blocker](session-ownership-risk.md) remains a production
blocker regardless of quiet DSP results. No subsequent phase begins automatically.


## Verification, provenance and evidence

Device: Pixel 6a, Android 17 / API 37,
`google/bluejay_beta/bluejay:DEV/CP41.260717.006/15938186:user/release-keys`.
The installed app was built from `ee71c83c884a42f94bc92a9acee7cf74fcd143a9`, SHA-256
`03c1d2e422e39c7d4cf894b25b6075168488a17bad292db0419d050ddea9e382`.
The corrected installed fixture was built from `ac8ef5cdc77ef97cd41025ceb864a700ad8bc5a0`, SHA-256
`efc4d31a250acd7ad1bfb4696523700a4434fd59e8da999d953f0fa565f02dd7`.
The app was independently checked by each collector and pulled again at shutdown. Both installed
APK artifacts are retained privately. Every accepted quiet case's saved route/volume, signal name,
full/half scale, track gain, fixed deadline and identical active session before/neutral/after release
were independently rechecked from the saved evidence.

The early `32775c6c-3fcc-4315-8eb1-64b4ca341087`, `3e308295-94a7-4505-8979-6b0b1387de08` and
`0db189ff-894f-4206-bbfd-b0f2cba89983` PCM recordings have no independently retained installed-fixture
APK pull. Their preliminary findings are supplemented by the artifact-verified matched captures,
not relabelled as verified fixture builds. Two further setup-incomplete attempts,
`e139ea83-8f89-47a4-b765-287357deb6b4` and `60ced5b2-7fd7-40fe-867c-45a28816701f`, have no PCM
and remain archived. The early half run's manual 100% write occurred after its capture deadline;
it does not prove capture placement. The overlapping matched repeats establish that finding.

Quiet gain-calibration run IDs, in the table's row order:
`25d17d5e-3c8e-47ce-a6a7-1c2d4a6408c2`, `d714c903-08b4-4a81-addb-db02d4557d9f`,
`8cc690c4-de70-438f-ba96-8dbda7ca3273`, `5508dbee-9302-4902-bd53-2780b02500bb`.

Accepted three-profile run IDs:

| Profile | Signal | Three independent runs |
| --- | --- | --- |
| REFERENCE | BASS_50 | `3c18c5f3-dda2-41ed-a5e9-2c0febb45dda`, `069f72dd-3ae3-4ee1-9622-66c122904da4`, `af441ac0-6c8a-40c4-8733-96f7eaa51217` |
| REFERENCE | MID_1000 | `31fdc7a7-3da5-4853-bcdb-524332e67c83`, `ec48bff4-b547-4ce6-887a-404e82db557e`, `4ea3a600-4ce8-4cb4-8606-52b10658eeb3` |
| PARTIAL_MINUS_3 | BASS_50 | `a9424187-d404-4b36-aee7-1cdd496edb95`, `7bcd6c53-ef58-4340-96ee-b032c2e5f31a`, `01ee5e36-f897-40a9-a26e-8a5dce489080` |
| PARTIAL_MINUS_3 | MID_1000 | `2e791937-ad44-4a69-8543-5be3d5fc296b`, `43550354-7c57-4ecf-81af-e2b1a4c2d8cd`, `45229fb9-7edd-4ab9-a5e6-c7e098e0c650` |
| FULL_MINUS_6 | BASS_50 | `317f0d74-07df-464b-834c-171bea4b339f`, `cd8d96ca-cbba-4c84-a838-86cc98e4bb4b`, `be2df01e-6555-426d-a8a1-d390a2e8d2c1` |
| FULL_MINUS_6 | MID_1000 | `a06141d6-ec7f-44d5-bbc1-238057e0beb2`, `7794ed90-e1bf-40ae-9654-e0c4f2aa320f`, `809af2b3-a753-4af7-a9fb-478fad42fbef` |

All 33 continuation playback/capture attempts have independent collector directories under
`research-evidence/phase-0/runs/mobile-speaker/2026-11-27/<run-id>/`, with original run metadata,
installed app provenance, raw diagnostics and checksum manifests. Later quiet cases add separately
checksummed `physical-supplement` evidence; PCM evidence has its own manifest. Existing original
manifests were not changed. Early host-protocol copies are archival snapshots; later case directories
also retain the exact executed host script. Actions and raw native evidence remain authoritative.

The private verification/index record is
`research-evidence/phase-0/runs/measurement-verification/2026-11-27/bd1ca934-f891-4d0e-b8a1-b64b333fdedc/`.
Its root manifest SHA-256 is
`d4066ecdc1a8cbc61e930bbffdf259cf34fa9f3078beebcc29297bcc1127b19c`.
It contains all 33 run locations and manifest hashes, installed APKs, analysis/source snapshots,
calibration/context audit, failed-setup evidence, test/lint records and terminal cleanup evidence.
The integrity sweep verified 191 existing manifests / 1,718 entries with zero mismatches;
its separately checksummed receipt brings the final sweep to 192 manifests / 1,719 entries.
Raw PCM, sensitive playback metadata and private archives are ignored and not committed.

| Check | Result |
| --- | --- |
| App JVM | 69 passed |
| Fixture JVM | 6 passed |
| Host collector / volume / steady analysis | 18 passed |
| Physical Android tests without playback | 5 passed: three configuration tests, public registration/release, package smoke test |
| App debug/release, debug Android-test APK and fixture debug builds | Passed |
| App debug / release lint | Zero errors; 22 / 20 warnings |
| Fixture debug lint | Zero errors; 20 warnings |
| Espresso launcher | Known initialization failure reproduced separately: `NoSuchMethodException: android.hardware.input.InputManager.getInstance` |

The fixture-playback Android announcement test was not rerun: it starts a different legacy signal
outside the quiet-source budget. Original physical regressions and the controlled separate-UID
runs above provide the authorized playback evidence. Existing tests were preserved. Release DEX
checks exclude the capture classes and both compensation definitions; its manifest excludes the
projection service and projection foreground-service permission. DynamicsProbeProfile matches
`8e9c367` byte-for-byte. No dependencies or SDK versions were changed.

Meaningful continuation commits: `ee71c83` (debug capture/applied-level gate), `ac8ef5c` (quiet
whitelist), `e924870` (capture placement/calibration), `d18edc5` (requested-sequence validation).
The final findings and stricter isolation/unmuted checks are committed separately after this record.

## Review gate and remaining blockers

Physical playback stopped after the composite guard cancellation. Observation was explicitly
stopped; both debug applications were closed. Terminal evidence shows no active fixture track,
nonzero-session insert, MediaProjection or capture service. Final speaker media index 8/25 was
independently verified. No automatic retry or further level increase followed the guarded stop.

Verified: speaker reference regression, applied-level checks, quiet gain ratios, two calibrated
upstream PCM channels, three-profile settled single-tone transfer, neutral restoration and release.
Plausible: the AOSP FFT/bin/window mapping helps explain why nominal +6 dB differs from the measured
50 Hz +3.69 dB; it is not a verified Pixel implementation trace. Notification contamination explains
the global guard event plausibly, but does not identify every source sample contributing to it.
Unresolved: calibrated limiter input, limiter-on/off response, downstream high-resolution capture,
transient/true peaks, stereo-linked gain reduction, transition artifacts, mixed-program overall
level, acoustic distortion, perceived benefit and complete projection-withdrawal lifecycle coverage.

No experimental profile recommendation or clipping-free claim is supported. Production approval
remains withheld, including the outstanding public atomic shared-effect isolation blocker. Review
this evidence before authorizing any further fixture stress or measurement approach. No boosted
Spotify, adaptive implementation, production notification/capture service, persistent attachment or
Phase 0.7.3 work follows from this continuation.
