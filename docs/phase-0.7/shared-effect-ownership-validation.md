# Phase 0.7.3.4 · Controlled shared-effect ownership validation

## Scope and independent review

This phase starts from `9c45927`. The independent report, *Bass Noir — Independent Android Audio
Architecture, DSP, and Production Feasibility Research*, was supplied by the project owner as
`~/Downloads/Research.pdf` (25 pages, SHA-256
`5a1adf340d33102d17a8428df93745766c3f8e34f337822270b3d509f435b3fe`).
The external document is a research reference. The authorized scope is the user's first
ownership experiment on a consenting, idle fixture.

The report found no supported public mechanism that independently attests an external native session
owner and atomically creates an isolated effect. It proposed a conditional compatibility model that
trusts intentional standard-contract participation and explicitly accepts bounded residual risk,
subject to construction, provenance, lifecycle and coexistence gates. That policy change requires
approval. The published equalizer implementations are evidence of different product policies. Their
existence cannot demonstrate isolation. [Prior provenance results](standard-effect-controller-provenance.md)

## Predictions recorded before experiments

The public `AudioEffect` documentation describes shared engines and priority arbitration. On the
pinned AOSP path, Java setup calls JNI, which creates the native client and accepts `ALREADY_EXISTS`.
AudioFlinger resolves the implementation descriptor and can reuse that implementation UUID on the
same session. The native handle's actual control, as opposed to the success of Java setup, governs
write permission. The examined native client rejects parameter writes without control and the server
also rejects non-controller parameter commands. AudioFlinger inserts a new handle ahead of an old
one with equal priority. The engine can inherit its enabled state on control transfer.
[Public AudioEffect contract](https://developer.android.com/reference/android/media/audiofx/AudioEffect) ·
[Java base class](https://android.googlesource.com/platform/frameworks/base/+/1cdfff555f4a21f71ccc978290e2e212e2f8b168/media/java/android/media/audiofx/AudioEffect.java) ·
[JNI](https://android.googlesource.com/platform/frameworks/base/+/1cdfff555f4a21f71ccc978290e2e212e2f8b168/media/jni/audioeffect/android_media_AudioEffect.cpp) ·
[Native client](https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libaudioclient/AudioEffect.cpp) ·
[AudioFlinger routing](https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/services/audioflinger/AudioFlinger.cpp) ·
[Thread and effect chain](https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/services/audioflinger/Threads.cpp) ·
[Handle arbitration and release](https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/services/audioflinger/Effects.cpp)

| Case | Prediction from the examined source |
| --- | --- |
| A · Clean | Supported inserts can create a disabled engine with control. DynamicsProcessing writes the requested parameters. BassBoost and Equalizer initially read capabilities. |
| B · Existing higher-priority owner | The sentinel retains control. BassBoost and Equalizer can return a non-controlling handle. DynamicsProcessing attempts a write to set the architecture, including with a null user config, and should throw when denied. An attempted write is distinct from a successful mutation. |
| C · Existing equal-minimum owner | The new handle can gain control before returning, including at `Int.MIN_VALUE`. DynamicsProcessing can reconfigure the shared engine. BassBoost and Equalizer can take control while keeping the publicly readable strength and bands unchanged. A successful setup can inherit the previous enabled state. |
| D · Different type | Implementation UUIDs normally select different modules. A chain can still reorder, and BassBoost and Equalizer can share implementation-internal LVM state per session. A property readback cannot establish equivalent output or rule out suspended processing. |
| E · Control loss | A higher-priority arrival can take over the same engine. A listener plus a direct control read can detect this. A fail-closed release avoids further writes or reclaim but cannot undo already committed configuration. |
| F · Partial construction | Base setup can complete before a subclass exception. DynamicsProcessing writes architecture first and then individual channel settings. There is no transaction or rollback in its Java constructor. An exception before the first accepted parameter and an exception after accepted parameters require separate evidence. No returned handle means the caller has no direct release. JNI finalization can eventually release native ownership. |

Releasing the controlling handle can promote a surviving handle and signal a control change, with no
configuration rollback. Depending on the thread/pin path an engine can remain until its session
references disappear. Java callbacks are asynchronous; late registration cannot observe events that
predate the returned object. These are source predictions, not public guarantees about OEM images.
[Java DynamicsProcessing](https://android.googlesource.com/platform/frameworks/base/+/1cdfff555f4a21f71ccc978290e2e212e2f8b168/media/java/android/media/audiofx/DynamicsProcessing.java) ·
[BassBoost](https://android.googlesource.com/platform/frameworks/base/+/1cdfff555f4a21f71ccc978290e2e212e2f8b168/media/java/android/media/audiofx/BassBoost.java) ·
[Equalizer](https://android.googlesource.com/platform/frameworks/base/+/1cdfff555f4a21f71ccc978290e2e212e2f8b168/media/java/android/media/audiofx/Equalizer.java)

## Experimental design

The separate-UID test-only fixture generated each positive session by constructing a fresh stereo
48 kHz PCM-16 streaming AudioTrack. It checked the track was initialized, stopped, and at frame
zero at each fixture read. Neither controller writes samples or calls playback or capture. The
host independently matched the fixture UID and PID to the AudioFlinger session reference and
corroborated inactivity from AudioService or audio policy before spawning the controller test.
ADB supplied independent observation and launched each test with a scenario and random run ID.
The native session number came from the authenticated fixture provider.

The fixture Activity arms one named scenario and run ID. A second explicit instrumentation
argument enables Bass Noir's side. Its client resolves the dedicated authority, verifies the
fixture is test-only with a different UID and matching signer, and claims a one-use lease with a
fresh nonce. The provider checks Bass Noir's calling package, Binder UID and signature. The
lease binds the authorized case and fixture-generated session to the authenticated UID, and lasts
at most 40 seconds in the Activity. Each operation checks the lease and the idle track. The test
also exercised repeated claim and missing lease rejection. An unauthenticated direct shell provider
call was rejected in both pilots. The ordinary fixture consent provider and both ordinary
attachment eligibility paths are unchanged. The controller probe runs from Android instrumentation
only. The disposable images ran with host audio disabled and the regular apps stopped between cases.

The fixture's DynamicsProcessing sentinel requested −7 dB input gain, active two-band pre-EQ
(71 Hz / −4.25 dB and 1177 Hz / +2.5 dB), unused MBC, post-EQ and limiter. Its BassBoost strength
request was 683. Equalizer alternated requested +430 and −290 mB, clamped to the reported range.
The native strength and band values are the comparison baseline. The controller used
`Int.MIN_VALUE` and, for DynamicsProcessing, the unchanged reference Depth 0 configuration or
null for the two designated cases. The controller never calls a configuration setter, enable or
disable after construction. The fixture enables its sentinel where predeclared, including one
enabled same-minimum-priority DP case. In case E the separately authorized fixture sentinel
arrives after initial control is confirmed. Both app readbacks and AudioFlinger snapshots record
engine IDs, descriptor, handle PID, requested priority, control and enabled state. Configuration
logs include all applicable public fields before and after. Logs mark construction returns,
exceptions, status callbacks and closure. The controller keeps its instrumentation process alive
for about 1.2 seconds after fixture closure to distinguish a surviving native client from eventual
process cleanup.

| Device | Build | Fixture / Bass Noir UID | Effect availability |
| --- | --- | --- | --- |
| Android 14 / API 34 desktop emulator | `UE2A.240712.001` | 10192 / 10190 | All three, with HIDL effect diagnostics and vendor `libdynproc.so` and `libbundlewrapper.so` listed |
| Android 17 / API 37 phone emulator | `CE2A.260420.051.A2` | 10234 / 10232 | All three, with AudioFlinger descriptor and handle evidence |
| Pixel 6a | No physical target connected during this run | — | Unobserved |

For both images the tested implementation UUIDs were DynamicsProcessing
`e0e6539b-1781-7261-676f-6d7573696340` (The Android Open Source Project), BassBoost
`8631f300-72e2-11df-b57e-0002a5d5c51b` and Equalizer
`ce772f20-847d-11df-bb17-0002a5d5c51b`. Matching UUIDs do not establish identical
vendor binaries, HAL transports or OEM behavior.

## Conflict matrix and results

**Equal-minimum-priority control takeover was reproduced for all three effects on both
images. DynamicsProcessing changed the surviving fixture engine's settings during
construction. A failed higher-priority-conflict constructor also left an inaccessible native
client that subsequently gained control of an enabled engine.**

| Scenario | Android 14 | Android 17 | Acceptance |
| --- | --- | --- | --- |
| A · Clean DP, BassBoost, Equalizer | All returned with control and disabled; DP read back the neutral reference architecture and configuration | Same | Supported on these idle implementations. Release and native cleanup verified. |
| B · Higher-priority DP sentinel | Constructor threw at the architecture write; sentinel retained control, enabled state and configuration while held | Same | No observed sentinel mutation while it controlled. Failed-handle cleanup criterion failed. |
| B · Higher-priority BassBoost and Equalizer sentinels | Both constructors returned the existing ID without control. Sentinel control, enabled state and settings persisted through release. | Same | No observed interference with the checked states while held. |
| C · Equal-minimum DP sentinel, disabled and enabled rows | Existing ID reused; controller took control and inherited enabled state. Settings changed during construction and persisted after fixture regained control. | Same | Control takeover and persistent configuration mutation. |
| C · Equal-minimum BassBoost and Equalizer sentinels | Existing ID reused and control changed. Strength and bands stayed unchanged after construction and release. | Same | Control takeover. Read-oriented constructors do not avoid arbitration. |
| D · DP with BassBoost or Equalizer in both directions; BassBoost and Equalizer with each other | Six rows showed two native modules and unchanged sentinel readbacks. Each new module remained disabled. | Same | No observed public configuration, control or enabled-state change in these construction-only rows. Processing interference unresolved. |
| E · Late higher-priority sentinel, all three engines | Control-loss callback released Bass Noir's handle. Fixture survived with control. | Same | No fallback, repair write, control reclaim or second constructor. |
| F · DP null configuration at higher and equal priority | Higher case threw at architecture write with a retained native client. Equal case took control and wrote defaults to the shared engine. | Same | Null is not a read-only path. Late failure after a successful parameter write is unresolved. |

In the equal-minimum reference DP rows the fixture's −7 dB channel input gain read back as 0 dB
after the other constructor, pre-EQ changed from two bands to seven, and the limiter became
in-use. Those changes were still present after Bass Noir released its handle and the fixture again
reported control. The enabled-sentinel row stayed enabled throughout the sampled stages. Null
configuration also replaced the sentinel with framework defaults in the tie row. The production
reference profile itself was unchanged.

In the higher-priority DP rows the Java exception was
`UnsupportedOperationException: AudioEffect: invalid parameter operation`, at
`DynamicsProcessing.setEngineArchitecture` with both supplied and null configs. The source and
readbacks support a denied first parameter write, with no observed sentinel configuration
mutation. AudioFlinger independently showed two clients on one engine during the failed case.
The Bass Noir process kept a non-controlling client after the throw, even though Kotlin got no
object it could release. Once the fixture closed its sentinel and released the AudioTrack, the
remaining client became the controlling client and the native module was still enabled, with
zero active tracks. Each failure row had at least four such post-closure snapshots. The
module was absent from the final dumps after instrumentation ended. The confirmed failure
is loss of deterministic caller-side cleanup within the live process. The lab used no forced
garbage collection, hidden cleanup API or restart during the sampling interval. No experiment
established a safe public trigger for an exception after an accepted parameter write, so
rollback behavior in that case is unresolved experimentally.

In all four DP pairings, native chain order placed BassBoost or Equalizer before DP regardless
of creation order. For the direct BassBoost/Equalizer pairings the pre-existing module stayed
first. BassBoost and Equalizer can also share native LVM bundle internals. The test kept the new
insert disabled. Equivalent output and processing suspension under playback remain unverified.
The idle experiment cannot establish digital or audible continuity. Readbacks after a
controller exits cannot rule out changes between samples. Native and public timestamps do not
resolve sample boundaries or imply an atomic authorization check.
[Cross-layer LVM and stacking analysis](aosp-audio-architecture.md#lvm-bassboost-and-equalizer)

## Product decision

Keep production attachment withheld. The independent report's conditional standalone candidate
is still a research model, but its low-priority-construction and post-loss release policy does
not provide defensible non-interference under the current requirements. A successful same-minimum
constructor can take control and change existing settings. A failing constructor can keep a live
handle that the application cannot release and that can later acquire control. A compatibility
list leaves both shared-engine failures and the independent session-binding gap open.

Any explicit reconsideration would have to decide whether a cooperative player contract can
authorize the target session and how the design would prevent these demonstrated interference
and cleanup failures. Neither is approved here. A session-owner-mediated design with demonstrated
isolation would be a separate product decision. The rest of the independent report's P0 work
remains outside this review. Phase 0.7.2.1 remains paused and partially validated. Adaptive and
offline DSP remain deferred.

## Reproduction, verification and private evidence

Install the debug app, debug instrumentation APK and test-only fixture from the same checkout.
On an isolated image, keep the fixture Activity visible. Launch
`com.developersbreach.bassnoir.sessionfixture/.IdleOwnershipActivity` with
`authorize_idle_ownership` set to a fresh canonical UUID and `ownership_case` set to a named
case in `OwnershipCase.kt`. The host confirms the fresh idle track matches the fixture UID
before invoking `IdleOwnershipTest#runAuthorizedCase` with the instrumentation arguments
`idleOwnership=authorize`, `ownershipRun` and `ownershipCase`. Use the same run UUID and case for
the fixture and controller. Observe `BassNoirOwnership` and independent AudioFlinger/AudioPolicy
snapshots. The archived host procedure contains the exact finite test sequences and assertions.

Both complete matrices ran at `b6fc65e`. All 21 cases per image corroborated a distinct,
idle fixture-owned session. Final native dumps showed no remaining case effect or session
reference, and the sampled chains included no Session 0 effects. Each image passed six
existing Android regression checks within the non-playback scope. The launcher Espresso
test passed on Android 14 and reproduced the known `InputManager.getInstance` initialization
failure on Android 17. Existing tests that intentionally play audio were left out.
The 69 app JVM tests, six fixture JVM tests and 18 host collector tests passed. The app debug,
release and debug instrumentation APKs and the fixture debug APK built. App debug/release
and fixture debug lint had zero errors. Release APK inspection verified the ownership
authority and code were absent. The Bass Noir debug APK contains just the visibility
query; the controller probe and shared test code are in the instrumentation APK.

The private archive is
`research-evidence/phase-0/runs/ownership/2026-11-27/52a4a0b1-9123-4d2c-b5cc-7c7f275232a7/`.
Its 2,181 verified SHA-256 entries include the unmodified independent report, installed
APK digests, run IDs, readbacks, native snapshots and preliminary work. The initial Android 17
collector stopped on a non-UTF-8 log record. The final matrix preserved raw log bytes and completed
both images. The preliminary records remain available. Review stops at this investigation.
