# Phase 0.7.2 · Controlled Spotify attachment

The Phase 0.7.2 fixture is the controlled frequency-response reference. This follow-up tests a single
Spotify installation in the visible debug lab. The fixture consent provider and the validated
DynamicsProcessing profile remain in use for fixture runs. See the
[fixture results](external-attachment.md) and [public discovery observations](observations.md).

## Eligibility and shared-engine boundary

The Spotify panel accepts a positive ID from a new implicit `OPEN` reporting `com.spotify.music`
with consistent package information. The prior device observation saw Android report the public
sender identity as unavailable. The candidate lasts five minutes from local receipt for authorization
and attachment. The operator explicitly authorizes the trial, confirms initial native preflight, and
then uses **Confirm repeated preflight and attach** after independently repeating the check. The
button records the operator's attestation and requests construction on the announced session.
ADB supplies evidence outside the app. The expected media route must remain the same from
authorization through attachment. A single reservation excludes the fixture, the manual probe, and
automated diagnostics.

Android can share a DynamicsProcessing engine across clients. Its constructor configures the engine
before the application can check enabled state or control. A clean AudioFlinger and policy preflight
reduces the risk of configuring an existing engine, and a race remains between the dumps and
construction. The lab uses `Int.MIN_VALUE` priority, then checks for control and a disabled engine
before it enables the validated neutral profile. A failure releases the handle. A valid mix capture
can use a Session 0 Visualizer. The effect target is always the positive authorized track session.
[Android DynamicsProcessing API](https://developer.android.com/reference/android/media/audiofx/DynamicsProcessing) ·
[AOSP constructor](https://github.com/aosp-mirror/platform_frameworks_base/blob/main/media/java/android/media/audiofx/DynamicsProcessing.java)

Matching CLOSE ends the run conservatively, including when its sender identity is unavailable.
A new eligible session, a changed expected route, observation shutdown, Clear history, manual
abort, lost effect control or disabled state also end the run. Manual release consumes the
authorization and leaves measurement available for a Dormant checkpoint. A new run needs a fresh
OPEN and new authorization. Missing announcements can leave an outdated candidate or an active
handle until an independent invalidation or operator action. Anonymous playback configurations
cannot establish Spotify's ownership, route, or playback continuity.

After the A2DP run below, the debug lab gained a headroom stop. While Spotify is Awakened above
0% Depth, a current-revision native mix peak at or above 0 dBFS ends the run and releases the
effect. It uses the existing optional mix meter, which samples periodically when available. The
stop responds to measured headroom. It cannot detect every brief peak, diagnose distortion or
attribute the mix to an individual track.

## Device procedure and private evidence

Use a new collector process for each case. Start with Bluetooth A2DP and the intended Spotify
segment paused. Keep both applications visible in split screen. Leave the media index and Spotify
normalization, equalizer, and playback settings at their recorded values. Stop Bass Noir's tone
and any fixture or unrelated playback. Establish a fresh observation before resuming Spotify.

```sh
python3 scripts/collect-diagnostics.py --serial DEVICE --kind external-attachment \
  --phase 0.7.2 --experiment Spotify-A-A2DP --purpose 'Spotify unprocessed baseline' \
  --playback-app com.spotify.music --expected-route bluetooth-earphones \
  --commit "$(git rev-parse HEAD)" --variant debug --apk app/build/outputs/apk/debug/app-debug.apk
```

The collector compares the installed base APK SHA-256 with the local artifact before capturing.
It prints the private staging directory. Keep operator notes there with Spotify settings, playback
position, repeatability, listening observations, and any missing evidence. After authorization,
wait for the initial dumps and verify the live Spotify track using the native PID/UID mapping,
session, output thread and audio policy port. Check the active track list for other sources and the
whole target session for a conflicting effect chain. Abort when any check is inconclusive. For an
attachment run, save a separate pair of pre-attach dumps in the same staging directory immediately
before confirming and attaching. Use `adb -s DEVICE shell dumpsys -t 4 media.audio_flinger` and
`adb -s DEVICE shell dumpsys -t 4 media.audio_policy`. Review both before triggering the constructor.
Automatic snapshots are asynchronous and serve as evidence for review.

| Case | Procedure |
| --- | --- |
| A · Dormant baseline | Authorize and confirm initial preflight. Record a settled checkpoint while the track plays. Check native mix peak and RMS, FFT where available, HAL power where available and absence of a target effect. Finish the test. |
| B · Depth | Start a new run and repeat native preflight immediately before attaching. Record Dormant → Awakened 0% → 50% → 100% → 0% → Dormant. Review each checkpoint before changing Depth. Stop on unexpected distortion, clipping, loudness change, lost control, session change, or playback disruption. |
| C · Release | Release while Spotify is still playing. Verify the same track remains active, the sole-handle chain disappears, unrelated chains are unchanged and Session 0 contains, at most, the measurement tap. Record the released checkpoint and finish. |
| D · Invalidation | Exercise pause/stop, same-session track transition, session recreation, observer exit, and practical route change in independent runs. Record unavailable signals as unverified and verify the final native chains. |
| Speaker | After passing the A2DP run, repeat relevant attachment and release cases on the speaker. Record whether the low-level FFT quantizes below resolution and use finite native meters separately. |

For each checkpoint, review native effect ordering, control, enabled state, both channels' readbacks,
track continuity and the measurement window. Compare equivalent musical positions where practical.
Spotify music varies over time, so its spectral comparisons are exploratory and the native insert
and readbacks are separate evidence. Listening observations need a listener on the selected route.
The collector archives success, cancellation and interruption under the ignored private
`research-evidence/phase-0/runs/` tree, with `run.json` and `SHA256SUMS`. The logs, native dumps, and
operator notes may contain sensitive playback information and stay private.

## Pixel 6a results · 27 November 2026

The device ran Android 17 / API 37, build `CP41.260717.006`, with Spotify `9.2.2.2593` and
the `bb473c7` debug implementation. The installed base APK SHA-256 was
`9c4f5b004d011fc62e79c02ba2b7b89eb2e4ed7999d6a9cdbb405e70d6c3b79f`. The A2DP media
index stayed at 14/25 in the baseline and Depth runs. The operator reported Spotify
normalization, EQ, crossfade and Automix off. Spotify displayed a Lossless badge. Earphone EQ
was requested off or neutral and its actual setting was unverified. The runner made no changes
to Spotify settings. The musical selection is recorded in the private notes.

### A · Discovery and unprocessed baseline

Bass Noir observed a fresh implicit OPEN for session `2617`. The package extra was
`com.spotify.music`; Android exposed neither sender package nor UID through the receiver.
AudioFlinger independently mapped session `2617` to Spotify's active stereo PCM float track.
Audio policy corroborated the same active session and track port on deep-buffer A2DP output 21.
That was the only active native track. Authorization and initial preflight left the target effect
chain empty, and the run logged no effect construction. The checkpoint measured −9.096 dB-relative
mix FFT bass and native peak/RMS of −0.73 / −7.14 dBFS. The last approximately three seconds of
available 50 ms A2DP HAL power bins ranged from −15.0 to −4.8 dB.

### B · Attachment, Depth and headroom

A new OPEN after pause and resume announced the same session. A separate, contemporaneous pair of
native dumps confirmed live playback, route and isolation before construction. The
`e0e6539b-1781-7261-676f-6d7573696340` implementation attached in insert mode at priority
`Int.MIN_VALUE`. The handle initially had control and was disabled. Both channels then confirmed
enabled and controlled at 0%, 50%, 100%, and return to 0%, with no configuration discrepancies.
At 0%, Pre-EQ and limiter were disabled. At 50%, Pre-EQ read back +3.00, +2.25 and +0.90 dB at
65, 130 and 250 Hz. At 100% those gains were +6.00, +4.50 and +1.80 dB. Native snapshots placed
the target insert before the separate Session 0 Visualizer mix tap.

| Checkpoint | Mix FFT bass, dB relative | Native peak / RMS, dBFS | Recent A2DP HAL power range, dB |
| --- | ---: | ---: | ---: |
| Dormant | −9.505 | −0.73 / −7.32 | −15.1 to −4.6 |
| Awakened 0% | −9.219 | −0.70 / −7.33 | −12.5 to −4.7 |
| Awakened 50% | −8.696 | +0.04 / −7.13 | −11.7 to −3.9 |
| Awakened 100% | −7.807 | +1.61 / −5.75 | −10.8 to −2.9 |
| Awakened 0%, return | −9.444 | −0.71 / −7.43 | −12.6 to −4.6 |
| Dormant after release | −9.064 | −1.00 / −7.12 | −12.8 to −4.8 |

The operator sought to about 0:55 for each checkpoint and captured a roughly three-second FFT
window several seconds after the seek. The native figures are samples nearest the checkpoint.
The HAL range uses the final six rows of 50 ms bins from the matching output's native dump.
The native and HAL taps have different timing, and seeks briefly interrupted the anonymous
playback signal. The active track, session and port matched across native checkpoints. These
music windows support an exploratory within-device comparison. The difference from the first
Dormant reading at 100% was +1.70 dB in the mix FFT bass aggregate.

Independent Phase 0.7.2.1 reproduction verified every file in this run's `SHA256SUMS`
before grouping successful global `getMeasurementPeakRms` readings by revision. These maxima
cover all logged readings, unlike the individual checkpoint samples above.

| State (measurement revision) | Readings | Maximum observed native mix peak, dBFS | Readings above 0 dBFS |
| --- | ---: | ---: | ---: |
| Dormant (2) | 77 | −0.11 | 0 |
| Awakened 0% (4) | 37 | −0.12 | 0 |
| 50% Depth (6) | 16 | +1.75 | 16 |
| 100% Depth (8) | 19 | +3.28 | 19 |
| Return to 0% (10) | 19 | +1.48 | 1 |
| Released (11) | 18 | −0.34 | 0 |

The sole positive return-to-zero reading occurred 369 ms after the logged neutral parameter
write; the next reading, 1,381 ms after that write, was −0.25 dBFS. AOSP Visualizer retains
per-buffer peak history across reads and does not reset it when this other effect changes
parameters. Retained history is therefore a plausible explanation, not a proven device cause.
A revision tag identifies the poll's configuration, not every sample in its native history.
See [headroom research](headroom-limiter.md) for reproduction, history limits and source analysis.
Lossless playback, normalization disabled and Spotify EQ disabled remain required conditions
for any eventual repeat; no boosted Spotify playback was repeated in Phase 0.7.2.1.

The original live check searched for an exactly zero native peak and missed positive values.
Offline review exposed the positive readings at 50% and 100% after the effect had been released.
The float mix readback indicates an overrun of nominal full scale. Acoustic clipping and audibility
were unverified. The Bluetooth run established native attachment and digital response but failed
the headroom criterion. The speaker enhancement follow-up was held. No boosted Spotify trial was
repeated with the new headroom stop. The remaining invalidation runs used 0% Depth.

### C · Release during playback

In B, release removed the sole target insert while the same native Spotify track was actively
playing. The Session 0 Visualizer stayed through the released measurement and was removed when
the run ended. The separate neutral C run independently observed the same release and continued
playback with no target effect. C ended with zero saved measurement checkpoints, so the collector
returned incomplete despite the app reporting successful release. The native release and terminal
snapshots were retained. The repeat on the final `f01d5a0` build confirmed neutral attachment and
release on recreated session `2713`, with a settled checkpoint on each side of release and the
same Spotify track active. The repeat used installed base APK SHA-256
`2607b8454e6a2fc922d911765301995bda5ba4d7ef2f630e83d6a3a2adc711f5`. The user supplied the track
and settings. No confirmed listening feedback about Depth, distortion, or interruptions was recorded.

### D · Invalidation and continuity

- **Pause.** A matching implicit CLOSE with unavailable public sender identity ended the run.
  Native post-release and terminal dumps showed the target insert gone. A brief stop/resume
  elsewhere in the session produced only anonymous playback changes, illustrating the missing
  announcement limitation.
- **Track transition.** The Next command changed Spotify media metadata. AudioFlinger showed the
  same active playback track and session `2617` with the neutral insert still present. The lab
  received no OPEN or CLOSE for the transition. Explicit release removed the insert.
- **Observer shutdown.** Stop observation separately removed the neutral insert. Spotify's
  original track remained active and the observer released both registrations.
- **Route change.** Android's media output picker moved playback from A2DP to the phone speaker.
  The app recorded `route_changed` and released. The terminal dump showed Spotify session `2617`
  active with no target insert. This was a cleanup test. Bluetooth was restored afterward.
- **Recreation.** Stopping Spotify's process caused the split window to close. The lab released
  on `activity_stopped`; no matching CLOSE was recorded before shutdown. After relaunch, a new
  observation received session `2713`. Native snapshots matched it to the active Spotify track and
  showed no insert or automatic reattachment. The exercise verified lifecycle cleanup across
  recreation. The run did not observe a new session arriving while the old handle was still live.

| Private archive case | Run ID |
| --- | --- |
| A · A2DP baseline | `f59e4a1d-8f82-4c18-b089-9f3a6c8e0ad2` |
| B · A2DP Depth and release | `a171be61-c9c4-47c6-b15a-59e004f0f8d5` |
| C · A2DP release, zero saved measurement checkpoints | `95772565-bb3e-4312-bc6d-f3b6e2c07dc1` |
| C · A2DP repeat with final build and two saved checkpoints | `2684e516-7b50-4084-9695-9d9cbc65aa59` |
| D · Pause and CLOSE | `b1c6d027-8436-4704-a7f2-4bb75831896d` |
| D · Track transition | `3463dc93-ed92-44f2-a965-23fd6e0d79a4` |
| D · Stop observation | `6bb17ea0-39d7-4c2d-9204-0363cf8ac9be` |
| D · Route change | `87d40178-3ce0-4e77-ad55-eac1ce0f8d19` |
| D · Old session shutdown | `a5b93d67-961e-410e-8054-98cf4efa0287` |
| D · Reopened playback observation | `6bf2ba63-2039-43f4-b560-e9319f01ddee` |

The archives are under `research-evidence/phase-0/runs/bluetooth-earphones/2026-11-27/`.
A route directory records the starting expected A2DP route. The route-change terminal snapshot
independently records the actual speaker output. Each `run.json` records artifact and device
provenance, and `SHA256SUMS` covers the private files. All ten new run manifests and the
original 15-file archive manifest were checked against the stored bytes.

## Validation and production limits

The final implementation passed 59 JVM tests and 10 collector tests. Debug, release,
instrumentation and fixture builds succeeded. Debug lint reported zero errors for both modules
with 21 app warnings and 13 fixture warnings. The release APK's DEX lacked the Spotify path,
package identifier and headroom-stop labels present in debug. On the API 37 emulator, five of six
Android integration tests passed, including fixture delivery, consent refusal for an ordinary
fixture OPEN, and framework configuration checks. The existing Espresso launcher test still
failed during initialization because `InputManager.getInstance` was unavailable. The headroom
stop is covered by the state-machine regression test with a current boosted sample at 0 dBFS.

The experiment leaves production questions around trustworthy session ownership and consent,
atomic shared-engine isolation, dependable lifecycle signals, gain headroom for real music,
route and OEM coverage, and a compliant foreground-service and permissions model. Measured
mix differences on this device establish neither general Spotify compatibility nor production
readiness.
