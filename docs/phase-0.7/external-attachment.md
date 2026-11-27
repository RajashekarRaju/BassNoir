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

## Validation and review gate

The debug and release app builds and the fixture debug build succeeded. All 52 JVM tests
and eight collector tests passed. Lint reported zero errors. The API 37 emulator passed five
of six Android integration tests, including the separate fixture's OPEN/CLOSE delivery
and its refusal to grant consent for an ordinary OPEN. The existing Espresso launcher test
again failed at initialization because `InputManager.getInstance` was unavailable.

The guarded path demonstrates native attachment, digital response and cleanup for a fresh
cooperating fixture. The test does not establish a safe way to open a shared engine or to
verify an ordinary app's ownership through the public discovery API. A Spotify trial still
requires review, explicit authorization and separate contemporary native preflight.
