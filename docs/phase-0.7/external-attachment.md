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

The checkout's private evidence belongs under the existing route, date and run ID hierarchy.
Use a separate archive for each experiment and verify its `SHA256SUMS`. Shared engines and the
separately gated Spotify experiment await review of the controlled results.
