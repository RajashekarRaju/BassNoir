# Phase 0.7.2 · Controlled external DynamicsProcessing

The experiment targets the separate debug fixture. It uses the existing DynamicsProcessing
profile and per-channel write, readback, and restoration code. The fixture supplies the same
48 kHz PCM signal as Phase 0.6, with full and half generated amplitudes. The legacy manual
BassBoost probe remains available. External DynamicsProcessing uses the fixture eligibility
gate in the debug lab. [Phase 0.6 method and reference](../phase-0/02-controlled-experiments.md)

## Eligibility and shared-engine boundary

The initial candidate comes from a positive, package-targeted fixture OPEN with verified
Android sender identity. The debug fixture must be visible, own the current AudioTrack, and
explicitly consent. Its provider checks the Binder caller and APK signing identity. Bass Noir
checks the resolved provider's package, signing identity and UID against the announcement.
A fresh challenge binds the reply to the current request and the fixture's playback generation.
The lab requires a separate user authorization and another fresh fixture confirmation on
Attach. It polls consent during a run and releases on matching CLOSE, withdrawal, generation
change, route change, or observer exit. The cooperating handshake requires API 34 or later.

Android documents that creating an effect for a session can reuse the engine of the same type.
Priority governs control arbitration. AOSP's DynamicsProcessing constructor writes engine
architecture and channel parameters after native setup, including when `cfg` is null. The
public API calls that inspect control and parameters require a successfully constructed handle.
Readbacks after construction describe post-construction settings. Native release can relinquish
the caller's handle, and the existing probe restores its post-construction snapshot while it
retains control. If construction fails after native setup, the caller may have no Java handle
with which to inspect, restore or release the engine. [AudioEffect API and control](https://developer.android.com/reference/android/media/audiofx/AudioEffect) · [DynamicsProcessing constructor source](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/media/java/android/media/audiofx/DynamicsProcessing.java#L176)

The lab uses minimum priority and requires an operator to confirm a fresh, isolated fixture chain
before constructing the effect. The fixture creates a new AudioTrack with no shared session ID or
effect. An independent preflight dump can confirm the active fixture track and inspect its chain.
The app has no public atomic chain-inspection and attachment operation. The isolated preflight is an
experimental condition and cannot establish a restoration guarantee for shared engines.

## Reproduce on the Pixel

Build and install the two existing debug APKs. Keep both activities visible in split screen,
pause other audio and leave Phase 0.6 Dormant. Run the same experiment separately on each route
with fixed media volume. In Bass Noir start observation. In the fixture start playback, enable
targeted delivery and identity sharing, and select **Consent and announce current session**.
In Bass Noir select **Authorize fixture test**. This starts measurement and reserves the lab
against its other manual and automated operations. Authorization leaves the native effect dormant.
If the installed app's existing Visualizer permission is off, choose **Allow spectrum capture**
and approve the Android prompt before collecting the baseline.

```sh
python3 scripts/collect-diagnostics.py --kind external-attachment --phase 0.7.2 \
  --experiment C --playback-app com.developersbreach.bassnoir.sessionfixture \
  --commit "$(git rev-parse HEAD)" --variant debug --apk app/build/outputs/apk/debug/app-debug.apk
adb shell dumpsys media.audio_flinger
adb shell dumpsys media.audio_policy
```

Collect a settled checkpoint with each state. Start with A, full PCM and no effect. Repeat B
with separate full and half PCM sessions. For C, independently check the fresh native effect
chain before confirming isolation on screen. Attach at neutral Depth 0, then set 50%, 100%, 0%
and Release. At every step allow the existing three-second measurement window to settle before
recording the checkpoint. D repeats cleanup using a corresponding CLOSE and observer shutdown.
E recreates the fixture track and checks that the old effect is gone and a new generation requires
fresh fixture consent and user activation. If a native operation or route check fails, end the
run and retain the archive with its recorded status.

Measurement uses the established Session 0 **Visualizer** for mix FFT, waveform-derived metrics,
and native peak and RMS. The **effect** uses only the positive authorized fixture ID. A checkpoint
requests independent AudioFlinger and policy snapshots. The global mix can contain other audio
and its tap position is device-dependent. Capture differences describe digital measurements.
Configured gains, readbacks and acoustic perception are separate observations.

## Device evidence

The Pixel 6a ran Android 17 / API 37, build `CP41.260717.006`, with both activities visible.
Native AudioFlinger and policy snapshots independently verified the fixture track, screen-selected
route and chain at each checkpoint. The fixture supplied a stable, repeatable signal. Bass Noir's
own tone was stopped. No external player other than the fixture participated.

### Built-in speaker

With speaker media volume fixed at 12/25, the unprocessed full and half PCM native peaks were
−42.41 and −48.44 dBFS. RMS was about −48.21 and −54.23 dBFS. The −6.03 dB peak and
approximately −6.02 dB RMS changes confirm the generated-amplitude control. At half amplitude,
the 8-bit FFT and waveform returned zero samples despite the valid native meters. The first
build therefore logged settled half-PCM measurements without a selectable FFT checkpoint.
The corrected lab can mark that condition as below resolution.

The isolated fixture session 2009 was the only DynamicsProcessing target. The native insert
implementation was `e0e6539b-1781-7261-676f-6d7573696340`, and the sole Session 0 effect was
Visualizer `b27271d9-64d6-413c-b316-80005ad09008`. The dump placed DynamicsProcessing on
the track session before the mix tap. Both native channels matched the requested profile,
including disabled Pre-EQ and limiter at 0%. Native readbacks and measurement revisions
corroborated the actual Depth sequence. The first build had a fixed 0% label on its checkpoint
event. The original logs are preserved, and that label is corrected in the next build.

| Step | Mix FFT bass, dB relative | Native mix RMS, dBFS | HAL stream power, dB |
| --- | ---: | ---: | ---: |
| Dormant baseline | −41.947 | −48.235 | −48.221 |
| Awakened 0% | −41.995 | −48.232 | −48.233 |
| Awakened 50% | −40.370 | −46.307 | −46.307 |
| Awakened 100% | −38.250 | −44.140 | −44.146 |
| Awakened 0%, return | −41.786 | −48.227 | −48.237 |
| Dormant after release | −42.066 | −48.200 | −48.220 |

At 100% Depth, the intentional bass bins at 46.875, 93.750 and 187.500 Hz rose by 3.06, 5.06
and 3.63 dB relative to the dormant baseline. The aggregate rose 3.70 dB, and downstream
HAL power rose 4.08 dB. The 937.5 Hz FFT reading moved by only −0.10 dB in that window,
but its 8-bit waveform estimate varied across steps. The earlier Phase 0.6 speaker
individual-session experiment measured a 4.32 dB mix FFT bass increase under its own
volume conditions. The similar direction and return to baseline support the external
fixture result. [Phase 0.6 controlled results](../phase-0/02-controlled-experiments.md)

| Speaker case | Private run ID |
| --- | --- |
| A, unprocessed full PCM | `1b5b1c38-4c4b-4dac-8101-1d8260652a7d` |
| B, full PCM | `dee0cba9-a450-4cde-9068-0e32ca3c5b22` |
| B, half PCM | `21b2ddfe-f47f-4a38-9ef8-c86714a783de` |
| C, six Depth and release checkpoints | `47df326c-fb33-4f41-ae10-0e4a40861cae` |
| D, consent withdrawal and CLOSE | `b3a723db-89f7-455d-adf5-6e6ddd986583` |
| D, stop observation | `84c3076e-4c16-419b-913b-993ad3015b13` |
| E, fixture session recreation | `ab7aa84b-6bf5-45fe-ad46-5b942c9fc0d8` |

The D post-release dump shows session 2017 still actively playing with its effect removed.
E started with that fixture track, renewed consent and repeated the isolation check before
attaching. Recreation released the old effect, and the native post-run dump showed the
newly playing session 2025 with no attachment. Stopping observation likewise removed the
effect while the fixture's session 2033 kept playing. Each planned invalidation ended as
`cancelled` with a successful release. The D archive has a separately checksummed APK
provenance correction. The collector read a rebuilt host APK while the installed build was
still the earlier revision, which was confirmed by hashing the installed APK itself.

### Bluetooth A2DP

On the same Pixel 6a, A2DP media volume was fixed at 14/25. Before collecting evidence,
the operator pulled each installed `base.apk` and matched its SHA-256 to the intended
artifact. The corrected application was built from `ab7f563`, and the fixture was
rebuilt from checkout `4f0870b` with its source unchanged.

| Installed APK | Version | Verified SHA-256 |
| --- | --- | --- |
| Bass Noir debug | 1.0 | `8e1f0319e997f3182c9237ec5445c2a163f0a5f21624f4aea65809ba27a33ef7` |
| Session fixture debug | 1.0 | `35a727d9517d23ecb6d2b0a5face822645833b466f875492cf5ecadd64703d14` |

The first Bluetooth baseline attempt, `40971fad-a27c-439d-b9e3-4e5b22ffc939`, verified
the active fixture track and its isolation. Android's existing capture permission was
off, so the collector archived the attempt as incomplete with zero checkpoints. That
attempt has its own native preflight and separately checksummed installation provenance.

After permission was granted, A and B reproduced the clean downstream baseline. The full
and half PCM runs both recorded a measurable FFT checkpoint at the same 14/25 media index.

| PCM measurement | Full | Half | Half minus full |
| --- | ---: | ---: | ---: |
| Mix FFT bass, dB relative | −15.377 | −21.380 | −6.00 |
| Native mix peak, dBFS | −14.410 | −20.430 | −6.02 |
| Native mix RMS, dBFS | −20.212 | −26.233 | −6.02 |
| Waveform RMS, dBFS | −20.220 | −26.236 | −6.02 |
| HAL stream power, dB | −20.223 | −26.250 | −6.03 |

The 8-bit tap on A2DP resolved the intended bass bins at both amplitudes. A separate
low-level speaker run was therefore needed to test the corrected floor handling.

In C, the corrected checkpoint records themselves logged Dormant → 0% → 50% → 100%
→ 0% → Dormant. Settled windows and effect readbacks corroborated each step. Both native
channels matched the requested configuration at 0%, 50% and 100%. At 100%, AudioFlinger
showed the DynamicsProcessing insert `e0e6539b-1781-7261-676f-6d7573696340` on fixture
session 2353, controlled by Bass Noir at priority `-2147483648`. The separate Session 0
chain contained only Visualizer `b27271d9-64d6-413c-b316-80005ad09008`. The released
checkpoint showed the same fixture track still active with the DynamicsProcessing
chain gone.

| Step | Mix FFT bass, dB relative | Native mix RMS, dBFS | HAL stream power, dB |
| --- | ---: | ---: | ---: |
| Dormant baseline | −15.372 | −20.217 | −20.218 |
| Awakened 0% | −15.395 | −20.233 | −20.238 |
| Awakened 50% | −13.281 | −18.200 | −18.188 |
| Awakened 100% | −10.940 | −15.893 | −15.914 |
| Awakened 0%, return | −15.394 | −20.243 | −20.241 |
| Dormant after release | −15.380 | −20.227 | −20.218 |

At 100%, the intentional bass bins at 46.875, 93.750 and 187.500 Hz rose by 3.47, 5.66
and 2.25 dB. The 937.5 Hz FFT reference moved by −0.03 dB. The mix and HAL returned
within 0.01 dB of baseline after release.

| Comparison with each run's own dormant baseline | Mix FFT bass at 50% | Mix FFT bass at 100% | Downstream HAL power at 100% |
| --- | ---: | ---: | ---: |
| Phase 0.7.2 A2DP at 14/25 | +2.09 dB | +4.43 dB | +4.30 dB |
| Phase 0.7.2 speaker at 12/25 | +1.58 dB | +3.70 dB | +4.08 dB |
| Historical Phase 0.6 A2DP at 10/25, individual-session effect | +1.98 dB | +4.20 dB | — |
| Historical Phase 0.6 speaker, individual-session effect | +2.20 dB | +4.32 dB | — |

The Bluetooth fixture ran at about −20.22 dBFS native baseline RMS with 0 dB track-port
attenuation. The Phase 0.7.2 speaker fixture ran at about −48.24 dBFS and −28 dB at the
track port, compared with −20 dB in the historical Phase 0.6 speaker capture. The
quieter 8-bit speaker tap gives a coarser FFT estimate. Both Phase 0.7.2
HAL measurements are consistent with Phase 0.6's separate Session 0 HAL measurements
of roughly +4.0 to +4.3 dB across routes and creation orders. These are digital
within-run comparisons under different route and volume conditions. Acoustic level
was outside the experiment. [Phase 0.6 comparison data](../phase-0/02-controlled-experiments.md) · [Archived operating levels](../phase-0/06-consolidation.md)

| A2DP case | Private run ID |
| --- | --- |
| A, unprocessed full PCM | `4fb3d48d-629b-4cb9-ada4-809ff86f27ad` |
| B, full PCM | `78a7621e-a619-441b-a040-b5f1584fb71d` |
| B, half PCM | `0e589f13-de3b-4e33-bdcd-299945adf640` |
| C, six corrected Depth and release checkpoints | `ea795f0d-2a03-40b0-8b2f-8c212e37471e` |
| D, standalone CLOSE | `9c386c3b-4b9e-4841-a4cf-7453075c4332` |
| D, withdraw consent | `e7daa1c0-4805-4f2a-ac51-50165b831b76` |
| D, stop observation | `6da3cb0b-b6b9-4cdc-8b1a-d5eea40d06a4` |
| E, fixture session recreation | `64b4f210-c47c-483a-9611-5bd47dd96b10` |

The D runs exercised CLOSE by itself, consent withdrawal, and observer shutdown as
independent actions. Each cancelled the attachment as expected and released resources.
Native post-release dumps showed the same active fixture sessions, 2361, 2369 and 2417,
with their effects gone. The fixture's withdrawal sends CLOSE, so these device runs
establish cleanup on that combined path. In E, the effect on session 2393 was removed,
and only the new fixture session 2409 was actively playing after release, with no
DynamicsProcessing chain.

### Corrected speaker FFT-floor check

Both installed APKs were rehashed before each speaker attempt. The first low-level
preflight reported 10/25, and by collection the speaker was at 14/25. The collector
recorded 14/25 at both boundaries of that run. Half PCM still registered at −50.24 dBFS
native RMS, with a measurable −43.251 dB-relative bass FFT checkpoint. This exploratory
run `92df5558-9e6e-479c-9f83-bacd6e6aa117` preserves the operating-level discrepancy.

The targeted repeat held the speaker at 6/25. The fixture's half-amplitude signal was
unprocessed. The corrected build recorded a settled checkpoint with
`global_fft=below_resolution`, 44 samples over 2,986 ms, and `-inf` for the aggregate,
every listed bass bin, and the 937.5 Hz reference. The waveform also quantized to zero.
Native peak and RMS remained valid at −62.00 and −67.80 dBFS, and downstream HAL power
was −67.79 dB. The record therefore distinguishes a finite digital signal from an FFT
reading below the 8-bit tap's resolution. This run is
`5c58854f-e578-49c3-bc47-dd57a39076bf`. The speaker was restored to its pre-adjustment
14/25 level after playback stopped.

### Evidence integrity

Each run has its own private directory in
`research-evidence/phase-0/runs/{bluetooth-earphones,mobile-speaker}/2026-11-27/<run-id>/`.
The collector recorded build, route, volume, checkpoints and completion state. Each
new archive carries checksummed installation provenance obtained before collection.
All Phase 0.7.2 run manifests and the original Phase 0 archive manifest verified.
The Bluetooth follow-up added eight successful A–E runs, counting the four expected
cleanup cancellations, plus the two separate speaker measurements and the incomplete
permission attempt.

## Validation and review gate

The debug and release app builds and the fixture debug build succeeded. All 52 JVM tests
and eight collector tests passed again during Bluetooth verification. Debug lint for the
app and fixture reported zero errors. The earlier API 37 emulator passed five
of six Android integration tests, including the separate fixture's OPEN/CLOSE delivery
and its refusal to grant consent for an ordinary OPEN. The existing Espresso launcher test
again failed at initialization because `InputManager.getInstance` was unavailable.

The guarded path demonstrates native attachment, digital response and cleanup for a fresh
cooperating fixture. The test does not establish a safe way to open a shared engine or to
verify an ordinary app's ownership through the public discovery API. A Spotify trial still
requires review, explicit authorization and separate contemporary native preflight.
