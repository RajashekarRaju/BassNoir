# Production implications and open questions

## Validated scope

- **Device-verified.** DynamicsProcessing on the app-owned session produced repeatable,
  Depth-dependent bass changes at the downstream global tap on speaker and Bluetooth A2DP.
  Global Session 0 DynamicsProcessing changed downstream broadband HAL power on those routes
  with the app-owned tone. The global Visualizer was upstream for Session 0 processing on both
  observed effect chains. [Controlled measurements](02-controlled-experiments.md)
- **Reported observation.** Earlier Session 0 BassBoost changed Spotify’s sound on the tested
  setup. The controlled runs used Bass Noir’s generated tone. They do not establish which
  third-party sessions encounter the same processing or measure their output.
  [Engine evaluation](01-objectives-and-engines.md)
- **Documented Android behavior.** An effect can target an AudioTrack or MediaPlayer via its
  session ID. Insert effects on the Session 0 output mix are deprecated. The platform can share
  an existing effect on a session and grant or revoke control. Public Visualizer capture scope
  does not identify a guaranteed position relative to an insert effect.
  [Android AudioEffect](https://developer.android.com/reference/android/media/audiofx/AudioEffect) ·
  [Android Visualizer](https://developer.android.com/reference/android/media/audiofx/Visualizer)

## Architecture implications

- Keep requested Awakened/Dormant, Depth, actual attachment/enabled/control, session eligibility,
  and route confidence as independent state. The production StateFlow store should remain
  authoritative across UI and any later service, notification or tile. Signal Path reflects
  expected media output. Active reflects a controlled, enabled effect on an eligible session.
  [State contract](../03-state-contract.md)
- Keep DynamicsProcessing the primary candidate behind a capability-gated backend. Explicitly
  distinguish an app-owned session from any authorized external session. Keep Session 0 in
  feasibility until its production scope, reliability and policy are resolved. The constructor
  can configure DynamicsProcessing before the app can read the shared engine, so the probe’s
  post-attachment snapshot does not establish full restoration of a pre-existing shared effect.
  [Current probe attachment](../../app/src/main/java/com/developersbreach/bassnoir/feasibility/probe/AndroidAudioProbe.kt)
- Keep capture separate from processing. A known downstream tap compared against its own
  controlled baseline can verify a test. Direct subtraction of the two Visualizer traces would
  also measure volume placement and mix differences. Preserve the distinction between configured
  gain, measured digital signal change, and acoustic output. The v2 animation and Signal Path
  can follow the handoff without any audio capture in the base experience.
  [Design system](../02-design-system.md) · [Tap and volume findings](03-android-signal-path.md)
- Keep raw logs and ADB-only power histories in the research workflow. The base production
  experience needs no Visualizer permission merely to indicate effect control or expected route.
  Review foreground-service eligibility and device coverage before designing persistent behavior.
  [Android implementation gate](../04-android.md)

## Open questions

| Question                                                                                               | Evidence still needed                                                                                                                                                                                                                           |
|--------------------------------------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Can Bass Noir discover and manage eligible third-party sessions through public APIs on the target SDK? | Validated session discovery, authorization, delivery and cleanup with playback from cooperating apps. No broad session discovery or app allowlist is established.                                                                               |
| How representative are the tested routes?                                                              | More device and OS builds, wired/USB, Bluetooth LE, multiple outputs, routing transitions and offload cases. The archived runs cover A2DP and speaker.                                                                                          |
| What is the frequency-resolved effect of Session 0 processing?                                         | A confirmed downstream signal suitable for spectral measurement, with unrelated playback controlled. HAL total power and a pre-effect Visualizer establish separate facts.                                                                      |
| What does 937.500 Hz do on the speaker at positive Depth?                                              | A higher-resolution downstream measurement or a controlled, stronger reference. The reproduced quantization anomaly invalidates the existing reference at that level.                                                                           |
| Does volume delegation behave the same on other effect implementations and at other volume settings?   | Paired controls at several levels, and native tracing where available. This device’s volume command and response were inferred from the matching reference implementation.                                                                      |
| Is the current profile suitable for varied content?                                                    | Controlled checks for perceived bass, loudness, clipping, limiter action, and effects of interacting system or app processing. No acoustic transfer function was measured.                                                                      |
| What can ship beyond the feasibility screen?                                                           | Resolve session eligibility, shared-effect ownership and restoration, service and permission policy, OEM compatibility, and lifecycle recovery. The device experiment does not establish a production permissions or foreground-service policy. |
