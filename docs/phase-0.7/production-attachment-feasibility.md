# Phase 0.7.3.0 · Production attachment architecture assessment

**Review verdict** · This assessment establishes no production architecture for a standalone
Bass Noir that safely enhances arbitrary third-party Android playback. Android supports
effect panels for participating players and public effects on known positive sessions.
The available interfaces do not combine trustworthy external session ownership, authorization,
and atomic isolation from an existing effect chain. The verified Spotify attachment establishes
technical feasibility under operator supervision on one Pixel build.

## Prior research checkpoint

Phase 0.7.2.1 is **paused and partially validated** at `a5ab256`. Phase 0.7.2.2 adaptive
bass implementation is deferred. The accepted fixed-level reference regressions covered A2DP
and speaker at applied 14/25. The gain-profile comparison used a Pixel 6a on Android 17 / API 37
(`CP41.260717.006`), speaker 10/25, track gain .05, and separate 48 kHz PCM16 single-tone
fixture signals bounded to .20. Each profile and tone had three accepted runs. Gains are
settled native mix RMS deltas from each signal's own Dormant baseline.

| Profile at 100% Depth | Absolute 50 Hz gain | Absolute 1 kHz gain | 50 Hz relative to 1 kHz |
| --- | ---: | ---: | ---: |
| Reference | +3.69 dB | −0.01 dB | +3.70 dB |
| Partial −3 dB | +0.69 dB | −3.01 dB | +3.70 dB |
| Full −6 dB | −2.31 dB | −6.01 dB | +3.70 dB |

Both compensation profiles reduced absolute output relative to Reference. Partial compensation
still increased absolute bass at this test point. Full compensation reduced absolute bass below
Dormant. The fixture-only public PCM tap was upstream of the observed effect and output
attenuation on this Pixel path. The downstream native meter can include unrelated audio, which
prevents session attribution. The composite comparison is incomplete after notification overlap
and a global headroom stop. Calibrated limiter input and response, real-music headroom, downstream
transient and true peaks, transition artifacts, stereo linkage, acoustic distortion, and perceived
benefit remain unresolved. The evidence supports no experimental profile selection.
[Measurement capability and quiet results](measurement-capability.md) ·
[Headroom and limiter investigation](headroom-limiter.md)

## Android's effect control panel architecture

| Public mechanism | Intended use and evidentiary limit |
| --- | --- |
| `ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION` | A cooperating player supplies its session ID and package as extras, optionally with content type. The controller can apply saved settings without opening UI. The extras are player-supplied inputs. |
| `ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION` | The player tells the controller to release its effects for that session and persist settings as appropriate. A controller needs independent cleanup when this optional signal is missing, stale or out of order. |
| `ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL` | A player launches a compatible Activity for a result, optionally providing the session and content type. It gives the user a player-initiated settings interaction. A result-based launch can expose the calling package through the Activity API. That identity does not attest to the ownership or isolation of a supplied session ID. |

An ordinary app can declare an exported Activity with a matching display-action filter. It can
also receive cooperating OPEN/CLOSE via a suitably exported runtime receiver while registered,
or via an eligible manifest receiver for a package-targeted delivery. An explicit player intent
can select a cooperating partner. An implicit Activity uses Android resolution, which may
include an OEM redirector. Offering a panel creates no default-app entitlement or special effect
privilege. No audio-effect-controller role was found in the API 37 public `RoleManager` stubs or
the reviewed AOSP role definitions.
[AudioEffect SDK contract](https://developer.android.com/reference/android/media/audiofx/AudioEffect) ·
[Activity.getCallingPackage](https://developer.android.com/reference/android/app/Activity#getCallingPackage()) ·
[Broadcast registration and delivery](https://developer.android.com/develop/background-work/background-tasks/broadcasts) ·
[AOSP role definitions](https://android.googlesource.com/platform/packages/modules/Permission/+/26231a7eac744c7d2a8fea4740926620f56b20c6/PermissionController/res/xml/roles.xml)

**MusicFX selection and routing are implementation details.** The reviewed Android 14 MusicFX
package declares a panel, OPEN/CLOSE receiver, and high-priority display redirector. Its
compatibility code selects an eligible panel, stores the choice and enables matching receivers
while disabling competing receiver components. That cross-package management uses MusicFX's
platform `CHANGE_COMPONENT_ENABLED_STATE` permission. A regular panel app can be a candidate
without acquiring that permission or controlling the selection.
[MusicFX manifest](https://android.googlesource.com/platform/packages/apps/MusicFX/+/refs/tags/android-14.0.0_r59/AndroidManifest.xml) ·
[MusicFX compatibility selection](https://android.googlesource.com/platform/packages/apps/MusicFX/+/refs/tags/android-14.0.0_r59/src/com/android/musicfx/Compatibility.java)

In the reviewed AudioService implementation, `MusicFxHelper` ignores already package-targeted
intents, chooses the first matching manifest receiver for the forwarding path, resolves the
reported package to a UID, tracks the reported open sessions, and sends a package-targeted copy
as the system. This bookkeeping does not match the session to a native track. A runtime observer
can see an original implicit delivery independently and cannot appear in the manifest receiver
query. The helper's keep-alive binding and UID-death CLOSE path name `com.android.musicfx`
specifically. A selected third-party receiver cannot count on inheriting that lifecycle behavior.
[AudioService registration and dispatch](https://android.googlesource.com/platform/frameworks/base/+/1cdfff555f4a21f71ccc978290e2e212e2f8b168/services/core/java/com/android/server/audio/AudioService.java) ·
[MusicFxHelper forwarding and cleanup](https://android.googlesource.com/platform/frameworks/base/+/1cdfff555f4a21f71ccc978290e2e212e2f8b168/services/core/java/com/android/server/audio/MusicFxHelper.java)

**Device evidence.** The API 37 emulator and Pixel 6a showed cooperating fixture deliveries.
Spotify on the tested Pixel emitted implicit OPEN/CLOSE and exposed no sender package or UID to
the lab. Researcher dumps independently corroborated the native session and separate system
forwarding to MusicFX. Brief playback changes sometimes lacked a matching announcement.
Bass Noir was a runtime observer in these tests. Installation, selection and delivery to a
third-party default panel across devices remain unverified.
[Observation record](observations.md) · [Controlled Spotify attachment](spotify-attachment.md)

### Discovery, permissions and lifecycle

- `registerAudioPlaybackCallback` and `getActivePlaybackConfigurations` are public since API 26.
  Ordinary callers receive anonymized active configurations. The API 37 SDK stubs expose no
  native session ID or player UID/PID accessor. MediaSession tokens and expected media routes
  cannot supply that mapping. The owner of its own AudioTrack or MediaPlayer knows its session ID.
  A cooperating Binder endpoint can attest its own generation and consent. Android supplies no
  ordinary-app proof for an arbitrary session number.
  [AudioManager SDK](https://developer.android.com/reference/android/media/AudioManager#getActivePlaybackConfigurations()) ·
  [AOSP anonymization](https://android.googlesource.com/platform/frameworks/base/+/1cdfff555f4a21f71ccc978290e2e212e2f8b168/services/core/java/com/android/server/audio/PlaybackActivityMonitor.java)
- API 31–33, the lower part of Bass Noir's supported range, lack the API 34 broadcast sender
  methods. On API 34+, `getSentFromPackage` and `getSentFromUid` can still report unavailable.
  The documented identity-sharing path is opt-in. A verified delivery identifies its sender.
  A system forward can identify the forwarder. Neither identity binds an extra to a native
  session. Android 11 package visibility can constrain queries, so a known partner can use a
  narrow `<queries>` entry as the fixture does. Package, UID and signing lookups can authenticate
  an installed endpoint but confer no right over other audio.
  [Broadcast sender identity](https://developer.android.com/reference/android/content/BroadcastReceiver#getSentFromUid()) ·
  [Broadcast identity opt-in](https://developer.android.com/reference/android/app/BroadcastOptions#setShareIdentityEnabled(boolean)) ·
  [Package visibility](https://developer.android.com/training/package-visibility)
- Bass Noir declares the normal `MODIFY_AUDIO_SETTINGS` permission. The positive-session effect
  APIs do not require playback capture, and that permission conveys no privileged routing
  identity or native-session ownership. The reviewed AudioFlinger source separately checks audio
  settings permission for output mix and has privileged checks for output-stage/device effects.
  Android 8+ limits implicit manifest broadcasts, Android 12+ requires explicit exported settings
  for manifest components with filters and restricts background FGS starts, and Android 14+
  requires relevant runtime receiver export flags and a justified typed FGS for applicable
  targets. Android 17 background-audio hardening adds constraints for audio activity. The
  system's MusicFX treatment and the lab's debug projection service do not establish an
  eligible production FGS type or reliable unattended start.
  [Normal audio settings permission](https://developer.android.com/reference/android/Manifest.permission#MODIFY_AUDIO_SETTINGS) ·
  [Manifest broadcast exceptions](https://developer.android.com/develop/background-work/background-tasks/broadcasts/broadcast-exceptions) ·
  [Android 12 component exporting](https://developer.android.com/about/versions/12/behavior-changes-12#exported) ·
  [Android 14 receiver flags](https://developer.android.com/about/versions/14/behavior-changes-14#runtime-receivers-exported) ·
  [FGS launch restrictions](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start) ·
  [FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types) ·
  [Android 17 background audio](https://developer.android.com/about/versions/17/changes/bg-audio)

## Shared-engine construction and ownership

All three public constructors perform native setup on the supplied session. In the reviewed
AOSP playback path, AudioFlinger looks up the session chain and reuses an effect with the same
implementation UUID, or allocates one. A newly created insert can coexist with another effect
type, so same-type reuse and whole-chain isolation are separate questions. Internal support can
also park a validly shaped session ID in an orphan chain when a playback thread is absent.
Successful construction neither proves a live track nor identifies its owner.
[AudioEffect SDK contract](https://developer.android.com/reference/android/media/audiofx/AudioEffect) ·
[AOSP AudioFlinger session routing](https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/services/audioflinger/AudioFlinger.cpp) ·
[AOSP thread construction](https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/services/audioflinger/Threads.cpp) ·
[AOSP UUID matching](https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/services/audioflinger/Effects.cpp)

| Effect | Framework constructor after native setup | While the new handle lacks control | With control of an existing module |
| --- | --- | --- | --- |
| DynamicsProcessing | Reads channel count, applies engine architecture, then writes channel input gain, EQ, compressor and limiter configuration as applicable. The one-argument constructor uses priority 0 and defaults. Passing null to the configurable constructor also builds and writes defaults. | AOSP rejects parameter writes while the handle lacks control. Constructor writes are status-checked and may throw before the caller gets a usable handle. | Constructor writes can affect an existing engine before the caller can validate control or enabled state. Impact and partial-write behavior depend on engine acceptance. There is no documented read-only DynamicsProcessing constructor. |
| BassBoost | Reads strength capability. It does not write boost strength or enable the module in its Java constructor. | Reading support or current settings is consistent with AOSP's non-controller path. Strength writes and enable changes are rejected without control. | The Java constructor can leave strength unchanged while acquiring control. Later strength or enable changes act on the shared engine. Strength can be fixed or rounded by the implementation. |
| Equalizer | Reads band count, preset count and preset names. It does not write bands, presets or enabled state in its Java constructor. | Capability and settings reads are distinct from mutation. AOSP rejects band, preset and enable changes without control. | The Java constructor can leave band settings unchanged while acquiring control. Later writes act on the shared engine and available bands and gain ranges vary. |

Primary framework sources.
[DynamicsProcessing](https://android.googlesource.com/platform/frameworks/base/+/1cdfff555f4a21f71ccc978290e2e212e2f8b168/media/java/android/media/audiofx/DynamicsProcessing.java) ·
[BassBoost](https://android.googlesource.com/platform/frameworks/base/+/1cdfff555f4a21f71ccc978290e2e212e2f8b168/media/java/android/media/audiofx/BassBoost.java) ·
[Equalizer](https://android.googlesource.com/platform/frameworks/base/+/1cdfff555f4a21f71ccc978290e2e212e2f8b168/media/java/android/media/audiofx/Equalizer.java)

- **Priority arbitrates control.** `Int.MIN_VALUE` ranks below any strictly higher priority.
  The SDK class description says higher priority takes over and otherwise control stays with the
  previous handle. The reviewed AOSP code inserts before an equal priority, so a minimum-priority
  tie can transfer control. A sole handle also gains control. The native client and server
  reject writes or enable changes while the handle lacks control. These checks do not make
  construction read-only and are subject to control changes across calls. The internal
  `ALREADY_EXISTS` result identifies a handle initially added without control in this path.
  Java accepts it during setup, and the public constructor does not expose it as a reuse test.
  [SDK priority description](https://developer.android.com/reference/android/media/audiofx/AudioEffect) ·
  [AOSP native client](https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libaudioclient/AudioEffect.cpp) ·
  [AOSP arbitration and command checks](https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/services/audioflinger/Effects.cpp)
- **Control and release do not provide a rollback.** On AOSP handoff, the surviving handle inherits
  the current enabled state and controls the same module with its current parameters. Opening a
  handle does not inherently enable a new module, but a reused module can already be enabled.
  Closing the last handle normally removes the module, subject to internal lifetime/pinning rules.
  Releasing a shared handle neither restores prior settings nor promises that unrelated clients'
  behavior remains unchanged. A constructor error also cannot undo an earlier successful write.
  [AOSP handle removal](https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/services/audioflinger/Effects.cpp) ·
  [AOSP playback-thread cleanup](https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/services/audioflinger/Threads.cpp)
- **No public atomic probe was found.** `queryEffects()` inventories implementations.
  `getId()`, `getEnabled()` and `hasControl()` describe a handle after setup. They cannot
  distinguish a newly created module from a reused one under control, or enumerate other
  session effects before setup. The general UUID constructor is hidden and the AOSP device-effect
  capability probe is a permission-gated system API for devices. Neither appears in the API 37
  public stubs. BassBoost and Equalizer offer less intrusive Java constructors, but still join and
  arbitrate a native engine. Neither provides an attach-if-empty or observe-only contract.
  [Public AudioEffect methods](https://developer.android.com/reference/android/media/audiofx/AudioEffect) ·
  [Framework API visibility](https://android.googlesource.com/platform/frameworks/base/+/1cdfff555f4a21f71ccc978290e2e212e2f8b168/media/java/android/media/audiofx/AudioEffect.java)

## Controlled ownership protocol for review

No ownership experiment was run in this phase. The current fixture's ordinary consent explicitly
requires `PLAYSTATE_PLAYING` and ordinary attachment requires isolated-chain confirmation. A
readback from that existing workflow could not answer the competing-handle question within this
phase's non-playback scope. A dedicated idle fixture test could check AOSP predictions on an OEM
build. Its results would not establish a public exclusivity contract.

1. Create a fresh, initialized, positive-session AudioTrack owned by the test fixture. Do not
   write samples, call `play()`, or start capture. Keep its lifecycle visible and bounded. Treat
   a missing idle track or unsupported effect as unavailable. Keep the ordinary fixture gate
   and normal debug attachment controls separate and unchanged.
2. Under a distinct explicit debug-only approval on each side, issue an authenticated one-use
   lease for this session, generation, effect and priority pair. Reuse signer, caller UID and
   nonce checks and the exclusive lab reservation. Accept only the test-only fixture. The test
   endpoint must never accept announcements from normal players or supply a Session 0 target.
3. Have the fixture hold one effect with known sentinel settings. Record its native effect ID,
   config, enabled state and control. Start disabled, and test the enabled state separately only
   with the track still unstarted. Compare a strictly higher fixture priority with a minimum
   priority tie on fresh sessions. Limit Bass Noir to one constructor and read/release so the
   constructor's effect can be isolated from later setters. For DynamicsProcessing compare a
   deliberately different valid config and the null/default path in separate cases.
4. The fixture reads before construction, after success or exception, and after release. Log
   public IDs, parameter/architecture readbacks, availability, enable/control callbacks, and
   surviving controller state. Use the same fixture owner handle throughout. Exact sharing,
   refused construction and rejected writes are distinct outcomes. Revoke the lease and release
   both handles and the track on exit, cancellation or deadline. Abort if the idle path cannot
   be established using public APIs. Playback to work around that result requires separate review.

## Production architecture comparison

Classifications apply to the intended standalone product. Public attachability and validation on
a controlled session are narrower findings than production support.

| Candidate | Supported reach and DSP fit | Discovery, permission, interference and lifecycle | Classification |
| --- | --- | --- | --- |
| **A · Positive-session DynamicsProcessing** | Public since API 28. Flexible EQ, dynamics and limiter. Fixture and one Spotify installation established insertion and readback. | Needs a known authorized positive session. No capture requirement. Optional external signals and the shared configuration writes during construction block reliable isolation. A control callback and operator-supervised cleanup cover only observed cases. Real music headroom remains unresolved. | **Unsuitable under current product requirements.** |
| **B · Positive-session BassBoost** | Public since API 9. Simple bass strength, possibly fixed or rounded, with little control over headroom. Device availability and playback-path support vary. | Same discovery and lifecycle limits. No capture requirement. Constructor queries strength capability but native setup can reuse an engine or transfer control. Subsequent writes can affect other clients. | **Unsuitable under current product requirements.** |
| **C · Positive-session Equalizer** | Public since API 9. Device-defined bands and ranges permit a bass contour with limited dynamics control. Active route and audio pipeline can affect applicability. | Same discovery and lifecycle limits. No capture requirement. Constructor reads capabilities but native arbitration can transfer control. Changing bands or presets modifies the shared engine. | **Unsuitable under current product requirements.** |
| **D · Session 0 output mix** | Historical lab compatibility evidence exists on selected routes. The SDK deprecates output-mix inserts such as BassBoost and Equalizer, and the reviewed DynamicsProcessing implementation warns on session 0. | Avoids per-player discovery by operating at mix scope. AOSP checks `MODIFY_AUDIO_SETTINGS` for this path. Shared-engine and unrelated-audio interference risk expands to the output mix, with route, OEM and playback exceptions. Session 0 has no player-bound lifecycle or authorization. | **Unsuitable under current product requirements.** |
| **E · Explicit cooperating-player integration** | A player can use supported APIs on its own stream and expose a deliberate user-controlled integration. Player-side DSP retains the most design flexibility. Existing fixture consent proves cooperation, with reach limited to partners adopting a protocol. | Authenticate a narrow control channel. The player can own processing and lifecycle, avoiding Bass Noir constructing a shared external engine. A delegated session ID alone leaves the same isolation problem. No capture or special role is required by a control-only design. Partner support, audio pipeline fit and lifecycle verification remain open. | **Plausible but requiring targeted verification**, with partner-only coverage outside the standalone compatibility promise. |

## Review gate and remediation order

- **Must fix before production.** Optional delivery, anonymized discovery, unavailable ownership
  proof, and the lack of supported atomic isolation are platform boundaries under the examined
  APIs. Native observations, package visibility, minimum priority, and an FGS cannot close those
  gaps. Even with a partner, independently constructing an effect on its session requires a
  defensible exclusivity design.
- **Implementation work if a viable path is authorized.** Partner authentication, a scoped
  generation and revocation protocol, idempotent release, renderer support checks, and honest
  UI state are tractable. Reliable background execution needs an independently justified policy
  and lifecycle model. Meter attribution, limiter validation and gain design remain separate.
- **Acceptable debug boundary.** The debug Compose lab wires Android adapters and the separate
  fixture. The engine code does not depend on fixture consent, Compose or capture. The lab
  already owns its attachment state and reservation. This assessment requires no production
  interface extraction, DI change, new permissions or service. Existing engines, profiles,
  tests, tools, guards and private evidence are preserved.
- **Next investigation for review.** If partner-only coverage is acceptable, assess a model where
  one willing player exclusively owns DSP and Bass Noir sends authenticated user requests,
  starting with a design review of consent, ownership and revocation. If standalone arbitrary
  playback remains required, hold production behind the missing platform guarantees. The idle
  fixture protocol can refine implementation evidence if it becomes material to that decision.

Verification for this assessment consists of the official SDK and pinned AOSP source review,
API 37 public stub inspection and documentation checks. No application code or test changed,
and no builds, device tests, or playback were run for this assessment. Historical results and
checks remain in their respective records. The phase stops at this review gate.
