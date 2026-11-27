# Phase 0.7.3.2 · Standard effect-controller provenance

**Verdict.** Android's result-based effect panel provides materially better caller provenance
than passive OPEN/CLOSE observation. It gives a participating player a bounded interaction with a
result, which survived panel recreation in the tested cases. It does not certify current native
session ownership, isolate an effect engine, or supply a reliable background lifecycle. The
compatibility-based standalone model remains a research candidate and production remains a no-go
under the existing safety requirements. Universal compatibility is outside the requirement.
[Cross-layer assessment](aosp-audio-architecture.md) ·
[Prior ownership assessment](production-attachment-feasibility.md)

## Scope and predeclared matrix

The app's new debug panel responds to the standard
`ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL` Activity action. Its only operations are displaying
the observed metadata, returning an observation result, cancelling, and recreating the Activity.
Its runtime receiver lives from Activity start to stop. A separate manifest receiver records
delivery while the panel is absent. Both reuse the existing announcement parser and matcher.
Neither path calls the attachment controller or creates, enables or configures an effect.
Both components are disabled by default and excluded from release. The app's instrumentation
runs as the app's own UID and opts in to these components only for this matrix. No scope,
permission or lifecycle changes were made to the existing attachment lab.

The separate debug fixture allocated positive ID tokens via `generateAudioSessionId()`. It
created no AudioTrack and made no playback or capture request. The standard action/extras and
result channel were exercised across the two app UIDs. Experiment trace UUIDs, sequence numbers
and a claimed send time are fixture diagnostics outside the Android contract. No case made an
ownership claim on the basis of the token. No Spotify or other media player was launched.

| Target | Build | Lab / fixture UID | Purpose |
| --- | --- | --- | --- |
| Android 14 / API 34 desktop emulator | `UE2A.240712.001` | 10190 / 10191 | First public sender identity API and result caller versus launch identity |
| Android 17 / API 37 phone emulator | `CE2A.260420.051.A2` | 10232 / 10233 | Direct result-launch identity support and current public receiver behavior |
| API 31–33 | No installed emulator image in that range | — | Observations unavailable. The API 29 images are below the app's minSdk 31. SDK source establishes the version boundary. |

The initial API 34 attempt reached the panel lifecycle while the emulator lock screen was still
covering its controls. The failed automation attempt is retained. The matrix was rerun after
dismissal. The ordinary shell could not enable individual disabled app components on either
image. The successful matrix used the app's existing public component-state API through its own
instrumentation, without root or added permissions.

## Panel selection, provenance and lifecycle

The standard display action advises the player to start the Activity for a result. The receiving
Activity can use `getCallingPackage()` to determine the result recipient. `getLaunchedFromPackage()`
and `getLaunchedFromUid()` are public from API 34. API 37 documents implicit identity availability
when an Activity is started directly for a result. This is separate from the opt-in for broadcast
sender identity. `getInitialCaller()` and `ComponentCaller` are available from API 35. These methods
describe an Activity participant or launch. They do not attest to ownership of supplied extras.
[Android effect-panel contract](https://developer.android.com/reference/android/media/audiofx/AudioEffect#ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL) ·
[Activity identity contract](https://developer.android.com/reference/android/app/Activity#getLaunchedFromPackage()) ·
[Activity sharing options](https://developer.android.com/reference/android/app/ActivityOptions#setShareIdentityEnabled(boolean)) ·
[ComponentCaller API](https://developer.android.com/reference/android/app/ComponentCaller)

| Interaction | API 34 | API 37 | Result and limits |
| --- | --- | --- | --- |
| Explicit component, for result, sharing off | Fixture calling package and Activity. Launch package and UID unavailable. | Fixture calling package and Activity. Launch package/UID and initial ComponentCaller also reported the fixture. | RESULT_OK with the matching trace. Confirms the result-channel participant even without the additional identity fields on API 34. |
| Explicit component, for result, sharing on | Fixture calling package and Activity plus launch package/UID. | The same, with ComponentCaller identity. | RESULT_OK and trace delivered. |
| Standard action limited to Bass Noir's package | Fixture calling package. Launch package/UID unavailable. | Fixture calling package and launch/component identity. | RESULT_OK and trace delivered. |
| Package-limited standard action inside Android's chooser | Fixture calling package and result recipient. Launch package/UID unavailable. | Fixture calling package and launch/component identity on this path. | RESULT_OK and trace delivered. The chooser had a single eligible package target. This does not characterize MusicFX redirecting to a third-party panel. |
| Direct fixture start without requesting a result | Reported positive ID and package were present. Caller and launch identity unavailable. | Same, including unavailable ComponentCaller identity. | Closing returned no fixture result. Valid-looking extras by themselves could not distinguish this from the result-based launch. |
| Deliberately mismatched package extra on a direct result launch | Platform identified the fixture while the extra named Bass Noir. | Same mismatch observable. | Back returned RESULT_CANCELED with no payload. App result identity and a player-supplied package claim are independent. |

The direct result case recreated the Activity before returning. Each run recorded a stop and
destroy with configuration-change status, then a recreated Activity with the saved encounter ID,
same session and caller fields, and a single matching result. After cancellation or finishing,
the runtime registration ended. A bare explicit lab launch also had no standard action,
no reported session and no result caller. These checks establish behavior for a bounded Activity
encounter. They do not demonstrate process-death recovery, background start eligibility, a
dependable CLOSE, or tracking a player after the panel exits.

With the experiment disabled, both stock images advertised the MusicFX redirector and standard
MusicFX Activity, with the redirector at the highest priority. Enabling the debug Activity added
a candidate while the unqualified fixture resolution still selected MusicFX. The fixture recorded
and blocked that launch. The stock redirector can normally choose/forward to a panel inside its
own compatibility policy. This phase inspected resolution without invoking a stock effect panel.
When MusicFX was temporarily disabled on the disposable images, the unqualified action
resolved to the observation panel and returned a result on both. MusicFX's default state and
both debug component defaults were restored after testing.
[MusicFX selector](https://android.googlesource.com/platform/packages/apps/MusicFX/+/refs/tags/android-14.0.0_r59/src/com/android/musicfx/Compatibility.java)

## OPEN/CLOSE delivery and provenance

The same finite fixture cases were run on both images. Targeted malformed and mismatched events
stayed inside the observation package. For implicit delivery the disposable image first excluded
MusicFX and verified the observation receiver was the only eligible manifest candidate for both
actions. The fixture also checked its visible receiver candidates before sending. This avoids
asking a real controller to configure an effect. The normal AudioService observer remained
eligible, which allowed a separate forwarding observation.
[Broadcast contract](https://developer.android.com/develop/background-work/background-tasks/broadcasts) ·
[Broadcast sender API](https://developer.android.com/reference/android/content/BroadcastReceiver#getSentFromUid()) ·
[AOSP MusicFxHelper](https://android.googlesource.com/platform/frameworks/base/+/1cdfff555f4a21f71ccc978290e2e212e2f8b168/services/core/java/com/android/server/audio/MusicFxHelper.java)

| Path | Delivery, identity and cooperative intent | Freshness, ownership and lifecycle |
| --- | --- | --- |
| Fixture package-targeted, panel visible | Runtime and manifest each received all nine messages in the scripted targeted series. Identity opt-in exposed fixture UID and package. This is evidence of a known sender deliberately targeting the lab in this test. | Extra values had independent validation. Receipt does not establish who owns a native track or that the session still exists. Runtime coverage ends when the panel stops. |
| Fixture package-targeted, panel absent | Manifest received all nine messages. The lab had no process before the case after a cache kill. No runtime delivery. | Demonstrates eligible targeted manifest delivery to an inactive process. It does not prove delivery to a force-stopped package, delivery of arbitrary implicit broadcasts, or end-to-end lifecycle reliability. |
| Explicit receiver component, panel absent | Manifest received both OPEN and CLOSE with the opted-in sender. | Explicit addressing selects a recipient. It gives no additional session proof. |
| Original implicit fixture send, lab visible and sole eligible manifest target | Each original OPEN and CLOSE reached the runtime observer and the manifest receiver in this setup. Sharing on exposed fixture identity. Sharing off exposed neither package nor UID. Receiver-side manifest intents had a component populated by Android. | A component field in the delivered Intent does not prove the sender explicitly addressed it. The isolated routing outcome should not be generalized to stock devices or other installations. |
| System-forwarded copy of the implicit send | Each original also produced a second delivery to each enabled lab receiver. The runtime copy carried the lab's package target. Public sender fields were unavailable. Native broadcast history independently identified separate UID 1000 transmissions. | The duplicate trace/sequence and the native caller establish separate forwarding here. Neither the reported package nor system forwarding certifies native ownership, freshness, or user authorization. System-app keep-alive and UID-death paths are not proven for a replacement panel. |

The targeted controls recorded duplicate OPEN, mismatched claimed package with verified
fixture sender, missing session, wrong session type and invalid zero ID separately. After a
valid CLOSE, a resent OPEN with the same positive number and a claimed timestamp about
60 seconds old was classified OPENED when identity sharing was off. The timestamp was a
fixture field, and the matcher operates on receipt order. A distinct test sent CLOSE for a
different positive ID while the original OPEN was outstanding. The matcher recorded
UNMATCHED_CLOSE and then accepted CLOSE for the original ID. Neither plausible sequence
nor a fresh receipt made any of these allocated numbers a verified playback session.

## Practical ownership and product assessment

The Phase 0.7.3.0 idle competing-effect protocol was reviewed and left unrun. This phase's
provenance tests already answer the material question about an intentional player interaction.
A sentinel-effect test could corroborate reuse, equal-priority takeover, mutation or release on
one device. Even a clean outcome would leave the lack of a public atomically isolated
attachment contract unchanged. There was no reason to create a competing effect in this phase.
[Idle-fixture protocol and native ownership analysis](production-attachment-feasibility.md#controlled-ownership-protocol-for-review)

| Residual risk or requirement | Classification | Consequence |
| --- | --- | --- |
| Malformed or mismatched input and user intent | Mitigated through supported mechanisms | Validate the schema, compare result-based caller with package claims when supplied, and require deliberate user activation. Identity availability determines which cases can safely be rejected. |
| Player omits the standard contract or user denies activation | Ordinary compatibility limitation | Show an unsupported or inactive state. A useful product could support a narrower validated set of players. |
| OEM resolution, route/offload, API identity and target delivery vary | Device-dependent behavior requiring qualification | Only qualify measured combinations. A panel installed on a device cannot assume it is selected, and the actual processing path may change. |
| Missing CLOSE, stop/recreation and foreground lifecycle | Mitigated through supported mechanisms for a bounded interaction | The visible Activity lifetime and explicit cancel/result are usable. Unattended invalidation and background eligibility remain unverified and require separate review. |
| Valid-looking stale ID, wrong native owner, or forged claim on a path without identity | Unresolved authorization risk | A genuine caller and deliberate user action improve provenance but still do not authorize arbitrary effects on the claimed number. |
| Same-type reuse, equal minimum priority, constructor changes, partial failure, other-type effects and missing rollback | Unresolved interference risk | Lower priority, `hasControl()`, different effect types or post-construction readback do not supply isolation. Informing users of compatibility limits cannot mitigate a shared-engine write. |
| Independent public session-owner proof and atomic attach-if-isolated | Fundamental public API limitation under the examined contract | No such mechanism was identified in the reviewed public interfaces. A separate documented platform or product model would be needed. |

**Recommended product decision.** Preserve compatibility-based standalone as a candidate, while
withholding production external attachment. The standard contract is a stronger starting point
than ambient observation, and the breadth of player coverage is a product choice. Relaxing
ownership or shared-effect safety to rely on ordinary panel behavior would require explicit product
reconsideration. This assessment supports retaining those requirements. Reopen the decision
only if a specific supported mechanism supplies trustworthy session binding and isolation,
or if the product deliberately changes to a separately reviewed ownership model.

Phase 0.7.2.1 stays paused and partially validated. Phase 0.7.2.2 stays deferred. The
DynamicsProcessing multiband opportunity, LVDBE bass-branch AGC, LVM bundle gain correction,
LoudnessEnhancer sample-driven compression, and deterministic float-PCM proposal remain available
for review. No configuration or adaptive control follows from the stronger caller evidence.
[Native DSP and offline proposal](aosp-audio-architecture.md#offline-deterministic-pcm-proposal)

## Reproduction and evidence

Use disposable read-only emulators on supported Android versions, with host audio disabled.
Install `app-debug.apk`, `app-debug-androidTest.apk` and the separate fixture debug APK.
Confirm the stock resolution and capture a native baseline. Use the app-owned
`EffectPanelProbeSetupTest#enableComponentsForIsolatedMatrix` with instrumentation argument
`provenanceMatrix=enable` to opt in. Launch
`com.developersbreach.bassnoir.sessionfixture/.FixtureProvenanceActivity` with a string Intent
extra named `case`. The matrix cases are `DIRECT`, `DIRECT_SHARED`, `PACKAGE`,
`PANEL_MISMATCH`, `MANUAL`, `CHOOSER`, `RESOLVED`, `TARGETED_COLD`,
`EXPLICIT_COLD`, `TARGETED_VISIBLE`, `MISMATCHED_SESSION` and `IMPLICIT_VISIBLE`.
The implicit case also requires `isolated_test_image=true` and exact resolver checks on the
disposable image. Do not send to a stock controller. Observe the `BassNoirProvenance` log tag.
Use the panel controls or Android Back to end the interaction. Restore the stock resolver and
run `EffectPanelProbeSetupTest#restoreComponentDefaults`. Verify native cleanup.

The two final device matrices used source checkpoint `fed7c4a`. The private archive, including
installed APK checksums, exact host procedure, individual fixture trace IDs, bounded logs,
system broadcast history, native before/after snapshots and regression results, is
`research-evidence/phase-0/runs/panel-provenance/2026-11-27/9a171233-c5d0-4f9f-b131-d33e8ae01752/`.
All 59 archived files listed in `SHA256SUMS` verified. No raw logs or APKs are committed. The
native snapshots showed no active tracks or effect chains at the recorded checkpoints.

| Verification | Result |
| --- | --- |
| App JVM, fixture JVM and host tools | 69, 6 and 18 passed, respectively |
| Builds | App debug, release and debug instrumentation APK, plus fixture debug APK, succeeded |
| Lint | Zero errors for app debug/release and fixture debug |
| Release boundary | Provenance Activity and receiver absent from the release manifest and DEX |
| Final emulator matrices | 13 fixture case launches plus a bare panel launch on each image, with default-state, opt-in and restoration assertions |
| Existing non-effect Android regressions | Four passed on each image, covering package smoke, config builders and package-targeted observation |
| Existing Espresso launcher | Passed on API 34. API 37 reproduced the known initialization failure at `InputManager.getInstance`. |

Existing Android cases that start fixture playback or construct a native effect were excluded
from this scoped run. Their source remains unchanged. Review stops at this evidence.
