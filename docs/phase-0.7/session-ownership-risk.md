# Phase 0.7.2.1 · External session ownership risk assessment

## Review-gate finding

**Production blocker:** this investigation identifies no supported ordinary-app mechanism that
both independently verifies an arbitrary external session's owner/authorization and atomically
constructs an isolated DynamicsProcessing engine without risking an existing shared engine.
The current Spotify procedure depends on privileged researcher evidence and operator checks.
It cannot be promoted to unattended production attachment. This is a bounded API/source assessment,
not proof that every possible cooperating-player integration is impossible.

No hidden APIs, root, signature permissions, session scanning, Session 0 effect fallback, persistent
attachment or background service was added. The fixture consent mechanism remains intact.
Phase 0.7.3 is not implemented. Phase 0.7.2 remains successful feasibility with production withheld.

## Mechanism classification

Categories: **1** public ordinary-app API; **2** supported but restricted/permission-dependent;
**3** debug/privileged diagnostics; **4** unsupported/unreliable for the proposed guarantee;
**5** unresolved. A supported API can still be unreliable as evidence of ownership.

| Mechanism | Class | Supported reach and remaining limitation |
| --- | --- | --- |
| OPEN/CLOSE receiver | 1; 4 for comprehensive discovery | Optional player cooperation. Extras report a session/package; players can omit announcements, target another panel, duplicate or delay them. No native-ownership proof. |
| getSentFromPackage/Uid, API 34+ | 1; 5 when unavailable | Platform delivery identity when shared/available. Spotify's tested broadcasts exposed neither. Identity proves delivery sender, not ownership of the number supplied or consent from every player sharing it. |
| Package/UID/signature checks | 1 | Corroborates installed package or cooperating Binder endpoint. Does not map arbitrary AudioTrack session IDs to their owners. |
| Fixture provider handshake | 1 (cooperating apps); 4 as arbitrary-player solution | Checks caller/signature, nonce, native session and current playback generation. Requires player cooperation; Spotify has no equivalent verified interface here. |
| Public active playback query/callback | 1; 4 for owner/session lookup | Public copies are anonymized. Session/UID/PID accessors in AOSP are system APIs, absent from ordinary SDK. Activity counts/attributes are useful only as anonymous activity. |
| Privileged playback configuration access | 2 | Platform permission/system access is not available to an ordinary utility. No signature permission requested. |
| App-owned AudioTrack/MediaPlayer session | 1 | Owner knows its allocated ID. A valid ID or successful construction is not independent evidence of another app's ownership. |
| MediaSession token / notification metadata | 4 for native audio session ownership | Different abstraction; not a trusted mapping to the native processing session. No notification-listener access added. |
| AudioEffect.queryEffects | 1; 4 for chain inspection | Lists available effect descriptors, not current target-session clients/architecture or an exclusive reservation. |
| Native AudioFlinger/policy/broadcast dumps | 3 | ADB corroborated Spotify UID/PID, session, route and chain. No equivalent ordinary-app dump workflow was found. |
| DynamicsProcessing constructor | 1; 4 for isolation guarantee | Can share a same-type session engine. Configures architecture/channels before app-level checks. No public attach-if-empty transaction or pre-construction snapshot. |
| Priority/control and listeners | 1; 4 for exclusive ownership | Arbitrates parameter control. Lowest priority does not request a private engine; control can change. Readback is post-construction. |
| CLOSE, route/control listeners, visible lifecycle | 1; 4 for complete invalidation | Useful conservative cleanup triggers. Missing events, same-session item changes and process gaps remain. No dependable global native-session invalidation feed established. |
| Foreground service | 2; 5 for eligible utility type | Requires justified type, permissions and legal start. It does not grant session discovery, ownership or isolation. |
| Session 0 insert fallback | 4 | Deprecated, globally scoped and unable to solve independent target-session ownership. Retained only in historical feasibility controls, not a production solution. |
| OEM/version universal behavior | 5 | Existing evidence covers one Pixel/build and API 37 emulator. Delivery, routing, offload, effects transport and policy vary. |

Primary sources: [AudioEffect API](https://developer.android.com/reference/android/media/audiofx/AudioEffect),
[BroadcastReceiver identity](https://developer.android.com/reference/android/content/BroadcastReceiver#getSentFromUid()),
[AudioPlaybackConfiguration](https://developer.android.com/reference/android/media/AudioPlaybackConfiguration),
[AudioManager playback query](https://developer.android.com/reference/android/media/AudioManager#getActivePlaybackConfigurations()).
The [prior public-API research](public-api.md) records AOSP anonymization and MusicFx forwarding
sources and the device observations. The current bounded verification reran the existing emulator
cross-UID delivery and consent-refusal tests, without adding external compatibility experiments.

## Shared-engine construction race

The [framework constructor](https://android.googlesource.com/platform/frameworks/base/+/1cdfff555f4a21f71ccc978290e2e212e2f8b168/media/java/android/media/audiofx/DynamicsProcessing.java)
performs native setup, obtains channel count, creates/expands a config, sets engine architecture,
then updates channels. Passing null constructs defaults; it is not a read-only attach. App calls to
hasControl, enabled and channel inspection happen after this constructor returns.

The [AOSP control arbitration](https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/services/audioflinger/Effects.cpp)
sorts handles by priority. In the reviewed addHandle implementation, a new equal-priority handle
can become the controller. Minimum priority reduces competition with higher-priority controllers;
it cannot prevent equal-priority sharing, another client arriving later or configuration before
Bass Noir's own checks. A higher-priority existing owner may cause writes to be rejected instead
of changed; rejection is not an isolation guarantee either.

The operator's dump → inspect → construct sequence has no lock across those steps. A second
client can create the engine between the last dump and construction. A successful disabled/control
check and matching readbacks cannot prove that no earlier client was affected. A failed constructor
may not leave a usable Java handle for the application's cleanup path. Restoration saves only the
post-construction state and requires retained control; it cannot reconstruct unknown previous
architecture. Do not claim shared-engine restoration from the sole-handle release experiments.

The credible production limitation is the absence of a demonstrated supported atomic reservation
or constructor that refuses an existing engine without configuring it. Further investigation must
remain non-invasive; do not intentionally interfere with an ordinary player's effects to test it.
A cooperative player could supply stronger consent and session-generation guarantees, but its
protocol still needs a credible engine-exclusivity design. That is an unresolved design option,
not an approved production path.

## Which Spotify steps can an ordinary app perform?

An ordinary app can register while visible, receive a cooperating OPEN, inspect supplied extras
and available delivery identity, request an explicit user action, construct a public effect for a
known positive ID, inspect its own enabled/control/configuration state, and release its handle.
It can query the expected media route, distinct from proving the target player's route.

The tested procedure additionally needed ADB to establish Spotify's native UID/PID/track ownership,
actual route, absence of conflicting chains and continuity after release. Package extras with
unavailable identity cannot replace those checks. Operator authorization approves a research
trial; it does not transform untrusted data into independent proof. No public API here establishes
exclusive chain ownership at construction time. A normal app therefore cannot reproduce the whole
safeguarded Spotify procedure with equivalent evidence.

## Foreground-service and version policy audit

The manifest remains unchanged: no new service, service type, background receiver or permission.
Public effects require the existing MODIFY_AUDIO_SETTINGS path; debug Visualizer uses the existing
RECORD_AUDIO permission. No mic input, Bluetooth, location, accessibility or capture access is added
for simulated compatibility.

Android 14+ requires an appropriate declared FGS type and corresponding permission. The
[service-type guide](https://developer.android.com/develop/background-work/services/fgs/service-types)
includes mediaPlayback for actual background playback and specialUse for valid uncovered use cases,
with declared subtype/review requirements. This utility's external DSP role has not been shown to
qualify as mediaPlayback merely because Spotify is playing. specialUse is a review question, not
an exemption. Android 12+ [background starts](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start)
are restricted; receipt of an audio-effect announcement is not a demonstrated blanket exception.
Notification permission does not grant a legal background start or effect ownership. Later target
restrictions, including boot and Android 17 background audio behavior, require device/policy review.
Do not select a production FGS type on the strength of artwork or this experiment.

Minimum SDK 31 means delivery identity on 31–33 is unavailable through the API 34 methods.
Fixture attachment consequently remains API 34+ and cooperation-dependent. An OEM MusicFX panel
or different routing/offload implementation may change delivery and effects behavior. No broader
OEM, historical Android version or application coverage was performed here.

## Architecture audit and remediation order

**Violations / must-fix before production:** independent arbitrary-session ownership/consent,
atomic shared-engine isolation and a justified service/start model remain unresolved. They are
research gates, not newly introduced production code violations. Production must not inherit the
operator-only Spotify path.

**Warnings:** global downstream metering is not target-attributable; callbacks and native history
are insufficient for stable adaptive control; sequential writes can yield intermediate channel
states. Keep measurement unavailable distinct from safe signal. Do not infer enhanced playback
from effect construction/readback alone.

**Acceptable deviations:** debug composition wires concrete Android effects and the controlled
fixture directly in the existing app module. State stays in ExternalAttachment's StateFlow;
engine code has no Compose, fixture, observer or debug-profile dependency. Pure gain-transition
and meter helpers live alongside their owners. No persistence, DI framework or production module
refactor was needed for the bounded experiment. The fixture remains a separate test-only UID.

**Next refactor/research slices:** finish physical open-loop DSP validation; review ownership and
exclusivity feasibility separately; only then design any cooperative production port and service
policy. Keep requested versus effective state separate if adaptive research is later approved.
Do not broaden the compatibility experiment or begin Phase 0.7.3 at this gate.
