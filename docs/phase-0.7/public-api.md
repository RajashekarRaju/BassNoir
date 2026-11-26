# Public Android discovery APIs

The app’s public API surface was checked against Android SDK 37. Build configuration sets
`minSdk=31`, `targetSdk=37`, and `compileSdk=37`. The table describes what an ordinary
application can use.

| API | Available information and cooperation |
| --- | --- |
| `AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION`, `ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION` | Public cooperation signals sent by the playback app. Both require `EXTRA_AUDIO_SESSION` (int) and `EXTRA_PACKAGE_NAME` (string). `EXTRA_CONTENT_TYPE` optionally carries music, movie, game, or voice content type. The receiver sees sender-supplied extras. |
| `ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL` | Public **activity** action. The documented caller starts the panel for a result and can supply the session and content type. It is distinct from OPEN/CLOSE and does not provide an ambient discovery feed. The lab does not register a control-panel activity. |
| `AudioManager.registerAudioPlaybackCallback` and `getActivePlaybackConfigurations` | Public since API 26. The query provides an initial snapshot and the callback reports updates. The public configurations provide audio attributes such as usage, content type and public flags. An anonymous playback record can represent Bass Noir or another app. |
| `AudioPlaybackConfiguration` | Its session ID and player UID/PID accessors are system APIs and are absent from the public SDK stubs. The exposed route accessor is deprecated in the reference source and unavailable for the anonymized copy. MediaSession tokens identify a different abstraction. |
| `BroadcastReceiver.getSentFromPackage`, `getSentFromUid` | Public from API 34. May give null/invalid UID if identity is unavailable. `BroadcastOptions.setShareIdentityEnabled(true)` permits a cooperating sender to share this identity. It defaults to false. |

[AudioEffect API](https://developer.android.com/reference/android/media/audiofx/AudioEffect) ·
[AudioManager API](https://developer.android.com/reference/android/media/AudioManager#getActivePlaybackConfigurations()) ·
[AudioPlaybackConfiguration API](https://developer.android.com/reference/android/media/AudioPlaybackConfiguration) ·
[BroadcastReceiver API](https://developer.android.com/reference/android/content/BroadcastReceiver#getSentFromPackage()) ·
[BroadcastOptions API](https://developer.android.com/reference/android/app/BroadcastOptions#setShareIdentityEnabled(boolean))

## Playback anonymization in AOSP

For public listeners, `PlaybackActivityMonitor` selects active configurations and creates
anonymized copies for callbacks and the current-state query. `AudioPlaybackConfiguration`
copies public attributes, clears the original client identity and device IDs, and replaces
the native session ID with an allocation sentinel. The documented API and this reference
behavior give the app no way to recover an external session ID from the playback callback.
[PlaybackActivityMonitor at 98852767](https://android.googlesource.com/platform/frameworks/base/+/98852767b32ccdd3f80385acf1855106bb83916c/services/core/java/com/android/server/audio/PlaybackActivityMonitor.java) ·
[Public active filtering at 65ffa6db](https://android.googlesource.com/platform/frameworks/base/+/65ffa6db9273/services/core/java/com/android/server/audio/PlaybackActivityMonitor.java) ·
[AudioPlaybackConfiguration source](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/media/java/android/media/AudioPlaybackConfiguration.java#436)

## Broadcast routing

**Implicit.** A sender can send OPEN/CLOSE without choosing a package or component.
Foreground context receivers matching the filter can be candidates for the original delivery,
subject to broadcast restrictions and platform behavior. In AOSP, AudioService also registers
for these actions and calls MusicFxHelper, which is a separate system forwarding path. The
helper looks for a manifest receiver through PackageManager, selects the first match in that
implementation, checks reported package/session bookkeeping, and can resend a package-targeted
intent as the system. An installed or OEM control panel can therefore affect which package
receives the forwarded delivery. A dynamically registered lab receiver is not a manifest
candidate for that lookup. The helper’s existence alone does not show that the original
implicit broadcast is consumed or that a specific device successfully forwarded it.
[AudioService registration and dispatch](https://github.com/aosp-mirror/platform_frameworks_base/blob/main/services/core/java/com/android/server/audio/AudioService.java#L1576) ·
[AudioService dispatch](https://github.com/aosp-mirror/platform_frameworks_base/blob/main/services/core/java/com/android/server/audio/AudioService.java#L10018) ·
[MusicFxHelper at ce3ca40b](https://android.googlesource.com/platform/frameworks/base/+/ce3ca40b4c21cf74bcf05afc14013a6ec0875dca/services/core/java/com/android/server/audio/MusicFxHelper.java#119) ·
[MusicFxHelper current reference](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/services/core/java/com/android/server/audio/MusicFxHelper.java)

**Package-targeted.** `Intent.setPackage` limits matching to that app, including matching
context registrations. If the sender targets Bass Noir and the observer is registered,
the sender is deliberately cooperating with it. A forwarded delivery can also present a
package-targeted intent. Inspect sender metadata separately when available.

**Explicit component.** An intent can name a specific receiver component. The lab supplies
only a context registration, so there is no named manifest receiver for this path. An
explicit delivery to another app’s declared receiver is outside the observer’s scope.
[Context receiver registration](https://developer.android.com/reference/android/content/Context#registerReceiver(android.content.BroadcastReceiver,android.content.IntentFilter,int)) ·
[Android broadcast guide](https://developer.android.com/develop/background-work/background-tasks/broadcasts)

## Identity and lifecycle

The reported package is untrusted. API 34 delivery identity can independently corroborate
that package when Android exposes the sender package and UID. A mismatch can arise from
forwarding or from inconsistent extras, so the lab records it without updating the session
matcher. No sender status proves that the sender owns the announced native session or grants
permission to modify it. A CLOSE may be sent by the player or synthesized by the system as
part of its own MusicFX cleanup.

Apps targeting Android 14+ declare an export mode for these runtime broadcasts. Context
receivers exist only while registered and can miss events before registration or after
unregistration. Android may queue some context-registered broadcasts for cached processes.
Most implicit broadcasts are restricted for manifest registrations targeting Android 8+.
The lab intentionally stops on Activity `ON_STOP` and does not try to stay alive for delivery.
Split-screen can keep the lab started while another app is visible. Delivery timing,
forwarding and effects of system applications require device observation.
[Android broadcast behavior and lifecycle](https://developer.android.com/develop/background-work/background-tasks/broadcasts) ·
[MusicFxHelper UID cleanup](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/services/core/java/com/android/server/audio/MusicFxHelper.java)

On the Pixel 6a, Spotify's tested build sent cooperating implicit OPEN and CLOSE with
a positive session ID. Android exposed no sender package or UID to the observer.
AudioFlinger independently matched that ID to Spotify's active track, and native
broadcast history independently identified Spotify as the original sender and MusicFX
as a recipient of separate system deliveries. Those native checks were used for
research. The public playback configuration remained anonymous and Bass Noir acquired
no authorization through the announcement. [Physical-device results](observations.md#physical-device--google-pixel-6a)
