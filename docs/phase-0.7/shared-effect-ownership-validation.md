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
[Java base and JNI](https://android.googlesource.com/platform/frameworks/base/+/1cdfff555f4a21f71ccc978290e2e212e2f8b168/media/jni/audioeffect/android_media_AudioEffect.cpp) ·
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
