# Phase 0.7.3.1 · Cross-layer AOSP audio architecture and practical feasibility

**Verdict.** External Android audio enhancement is technically possible. The Spotify experiment
demonstrated it on one Pixel path, and Wavelet and Poweramp document a narrower compatibility
model built around player participation. A standard-contract standalone app is a separate research
candidate from partner-owned DSP. This review did not find a way to ship it under Bass Noir's
current ownership and shared-effect isolation requirements.

Phase 0.7.2.1 remains paused and partially validated. Phase 0.7.2.2 remains deferred. This is a
source assessment after `b549f87`. The reference engine, compensation profiles, lab, fixture,
safeguards, tests and private evidence are preserved. No playback, capture, device test,
profile change, partner integration or production implementation was performed.

## Cross-layer map and evidence boundaries

| Layer | Responsibility and what Bass Noir can observe |
| --- | --- |
| Player and SDK | AudioTrack/MediaPlayer own their sessions. A participating player can announce or open a panel. Java AudioEffect subclasses configure a requested type on the supplied session. A Java handle and its readbacks describe the selected module, while actual insertion depends on the native pipeline. [AudioEffect SDK](https://developer.android.com/reference/android/media/audiofx/AudioEffect) |
| Native client and policy | Framework setup crosses JNI to the native AudioEffect client, which submits the session, type, priority and attribution to AudioFlinger. Audio policy selects outputs. AudioFlinger finds eligible threads by session, creates or reuses a module and arbitrates handle control. [Native client][native-client] · [AudioFlinger][flinger] · [Thread setup][threads] |
| Playback thread and effect chain | In a mixed PCM path, track/session processing feeds the output mix. AudioFlinger selects insert order and delegates volume to an enabled controller where present. Fast/raw, direct, offload, mmap and spatializer paths have their own compatibility and processing rules. [Thread compatibility][threads] · [Chain ordering and volume][chains] |
| Transport and implementation | AOSP routes through HAL adapters. The AIDL client queries descriptors and creates effects via the factory. It moves effect audio through FMQs and waits for status. HIDL has a separate effect interface. Configuration maps effect UUIDs to libraries and can map pre/post-processing to streams or devices. An OEM can supply different libraries or processors. Ordinary apps see SDK descriptors, while HAL factories, data queues and chain topology stay behind the platform boundary. [AIDL adapter][aidl-client] · [Factory client][aidl-factory] · [Example factory service][factory] · [AIDL IEffect][ieffect] · [HIDL IEffect][hidl-effect] · [Example legacy config][effect-config] · [Example AIDL config][aidl-config] |

The reviewed `frameworks/av` revision is `e2f098935447ca4945946de5cb69db843fe3f003`.
The linked framework/JNI files use `frameworks/base` at `1cdfff555f4a21f71ccc978290e2e212e2f8b168`.
The HAL schema, example service and VTS use `hardware/interfaces` at
`1a56e38edc2f2f6189ef405ee1edce554e15cbc0`. They are pinned reference trees, without a claim
that they were built together or exactly identify the Pixel binaries. MusicFX selection is
compared with the Android 14 source tag. The Android 9 release tree already contained the legacy
DynamicsProcessing implementation, while the pinned tree includes legacy and AIDL wrappers
around its DSP core. Android platform documentation describes AIDL from Android 14. A transport
change does not itself identify the DSP library. For example, the HAL tree's
`DynamicsProcessingSw::effectProcessImpl` is a passthrough example, while its example service
config names the real `libdynamicsprocessingaidl.so` for the configured effect.
[Android 9 release source](https://android.googlesource.com/platform/frameworks/av/+/refs/tags/android-9.0.0_r1/media/libeffects/dynamicsproc/) ·
[Android AIDL Audio HAL](https://source.android.com/docs/core/audio/aidl-implement) ·
[Legacy wrapper][dp-legacy] · [AIDL wrapper][dp-aidl] · [Example passthrough][example-dp] ·
[Example service config][aidl-config]

## DSP engines and headroom

| Engine | Public controls | Reference behavior and fit |
| --- | --- | --- |
| DynamicsProcessing | Input gain, pre/post EQ, multiband compression with per-band controls, linked limiter, channel config and resolution preference | Supports native level-dependent bass shaping in principle. The reviewed frequency-domain limiter responds to energy, with no final sample-peak clamp. The existing reference profile has MBC disabled. |
| BassBoost / LVDBE | Nominal strength 0–1,000 and capability/current-strength readback | AOSP LVM combines filtered bass, signal-dependent branch gain and bundle-level attenuation. Useful reference for headroom, with limited public tuning and implementation-dependent behavior. |
| Equalizer | Band count, centers, ranges, levels and presets | AOSP LVM uses a cascade of biquads plus shared headroom management. A low band can shape bass if the device exposes suitable bands. Equalizer provides no public exposure of the bundle gain or a bass-specific dynamics stage. |
| LoudnessEnhancer | Positive-session target gain in millibels and readback | AOSP applies gain ahead of a stereo-linked broadband compressor and saturates its output. Useful for comparing dynamic behavior. It provides no public frequency-selective or limiter configuration. |

### DynamicsProcessing

`DP_configureVariant` and `dpSetFreqDomainVariant_l` round the requested frame duration to a
supported power-of-two FFT block with half overlap in the wrappers examined. The documented
time-resolution preference does not establish that a separate algorithm is present on a
particular device. The reviewed wrappers instantiate DPFrequency for the frequency-resolution
path. `DPFrequency::configure` and `processSamples` maintain per-channel rings, apply split
square-root windows and feed overlap-add synthesis. Insufficient output at startup can be
zero-filled. Callback size, FFT hop size and end-to-end latency are distinct.
[Java public config][dp-framework] · [Legacy variant setup][dp-legacy] ·
[AIDL variant setup][dp-aidl] · [Frequency core][dpf]

| Processing step | Pinned reference behavior |
| --- | --- |
| Input gain and pre-EQ | `updateParameters` builds the per-channel per-bin gain vector. Broadband input gain still applies when Pre-EQ is bypassed. Gain edges map to frequency bins, so a configured gain need not appear at the same magnitude in a measured single-tone window. |
| Multiband compression | `processFirstStages` derives window-compensated band energy and smooths its envelope per FFT advance, with different attack and release. Threshold, ratio and soft knee govern compression, while the noise-gate threshold and expander ratio govern the low-level region. In this source, MBC pre-gain shifts detector input. Post-gain multiplies the branch. Each channel has separate band envelopes. The loop copies the per-band enabled field during setup but does not gate the per-band calculation on that field in the reviewed processing body. Stage and band bypass behavior therefore need separate verification. |
| Post-EQ and limiting | Post-EQ applies its own bin gains before the limiter. The limiter computes smoothed wideband spectral energy. `processLinkedLimiters` takes the lowest gain factor of members in a link group and applies it to those channels. This links the limiter rather than the MBC envelopes. |
| Output and transitions | `processLastStages` applies the linked factor, limiter post-gain and delegated output gain before inverse FFT and resynthesis. Overlap tails are added afterward. No final sample clamp appears in this float path. Gain vectors are refreshed at processing calls and MBC cutoff changes can reset envelopes. Attack/release and overlap smooth some changes, while sequential SDK writes and architecture reconfiguration have no sample-synchronized transition guarantee. |

These are source observations. In particular, the MBC pre-gain interpretation also matches the
expected-output equations in the AIDL VTS test `IncreasingPreGain`. The band-enabled observation
is a candidate regression test and is unverified on the Pixel. Neither limiter link-group
readback nor a configured negative threshold proves stereo gain reduction or a sample ceiling.
[Frequency core][dpf] · [DynamicsProcessing VTS][vts-dp] ·
[Phase 0.7.2.1 limiter findings](headroom-limiter.md)

**Native adaptive bass hypothesis.** A fixed public MBC configuration can apply low-band
makeup gain and compress that band as its envelope rises. Broadband input trim can reserve
headroom, and linking the final limiter can avoid independent limiter gains across stereo
channels in the checked implementation. This is native signal-dependent processing without a
polling app controller. It supports a bounded hypothesis of bass emphasis on quieter passages
with less emphasis as bass gets loud. It provides no program-loudness target, verified
true-peak ceiling, stereo-linked MBC, or proof of loudness preservation. Compression and
compensation can reduce absolute bass or mix level. No configuration is selected.
[Public DynamicsProcessing API](https://developer.android.com/reference/android/media/audiofx/DynamicsProcessing) ·
[Native band and limiter processing][dpf] · [Quiet gain results](measurement-capability.md#verified-single-tone-results)

### LVM BassBoost and Equalizer

- **Two gain mechanisms.** The AOSP legacy `BassSetStrength` and AIDL `setBassBoostStrength`
  map 0–1,000 to integer 0–15 at a 90 Hz center and call bundle gain correction. Returned
  requested/saved strength can conceal that internal quantization. `LVDBE_Process` works on
  a copy with optional high-pass, forms a mono branch, band-passes it and mixes it back into
  each channel. `AGC_MIX_VOL_Mc1Mon_D32_WRA` observes the greatest absolute pre-clamp sample
  across processed channels for each frame. Above target it reduces subsequent bass-branch
  gain multiplicatively. Below target it moves gain toward its configured maximum by small
  steps. It also smooths the volume gain and clamps written output. Filter coefficients,
  target/attack/recovery and branch compensation are native details outside the Java
  strength control. Shared mono bass can behave differently for in-phase and opposing stereo.
  [Legacy strength mapping][lvm-legacy] · [AIDL strength mapping][lvm-aidl] ·
  [LVDBE filter and mix][dbe] · [LVDBE control][dbe-ctl] · [AGC implementation][agc]
- **Bundle gain is distinct from signal-dependent AGC.** `BundleContext::limitLevel` estimates
  potential gain from enabled BassBoost, EQ band settings and cross terms, plus virtualizer
  contribution. It lowers bundle volume when the estimated boost would consume the available
  level. The wrapper's separate LVM headroom setting defaults off in this reference, while
  bundle gain correction still runs. `LVM_Process` runs active volume before EQ and DBE.
  Increasing strength can therefore lower broadband level while the DBE AGC also restrains the
  bass contribution on peaks. This plausibly explains the historical report of decreasing
  loudness with increasing strength. The device's exact LVM implementation, internal gains
  and cause of that report remain unverified. No new level or listening evidence was collected.
  [AIDL bundle gain and defaults][lvm-aidl] · [LVM processing order][lvm-process] ·
  [Historical BassBoost observations](../phase-0/01-objectives-and-engines.md)
- **Equalizer is coupled within LVM.** `LVEQNB_Process` applies the nonzero bands through
  biquads and handles bypass mixing. The reference bundle exposes five centers at approximately
  60, 230, 910, 3,600 and 14,000 Hz with a reported ±1,500 mB range. The Java SDK requires
  querying band layout and range. A named band gain on a vendor effect cannot be assumed to
  describe this filter response. Legacy bundle contexts and AIDL `GlobalSession` group multiple
  effect types by session. A distinct EQ UUID may avoid same-module reuse with BassBoost
  yet still change the shared gain calculation or processing order.
  [EQ core][eq] · [AIDL descriptor ranges][lvm-cap] · [Shared session state][lvm-session] ·
  [Equalizer SDK](https://developer.android.com/reference/android/media/audiofx/Equalizer) ·
  [BassBoost SDK](https://developer.android.com/reference/android/media/audiofx/BassBoost)

### LoudnessEnhancer and effect stacking

`LoudnessEnhancerContext::process` converts the mB target to linear gain and applies it before
compression. `AdaptiveDynamicRangeCompression::Compress` uses the larger absolute sample of
the stereo pair, a knee derived from target gain, and a common gain. This core uses a 7:1 ratio
and nominal 1 ms attack / 15 ms release constants. It then clamps each sample in its internal
16-bit-scale range. The AIDL wrapper converts back to float. That final clamp can trade an
overrun for waveform distortion and says nothing about later stages or intersample peaks.
The reference is a useful contrast with DPFrequency's block-energy dynamics and LVDBE's
bass-branch AGC. The public target-gain API exposes none of its timing, ceiling or band control.
[LoudnessEnhancer SDK](https://developer.android.com/reference/android/media/audiofx/LoudnessEnhancer) ·
[Legacy wrapper][le-legacy] · [AIDL gain path][le-aidl] · [Compressor core][le-drc]

AudioFlinger orders inserts by descriptor preferences and uses an enabled effect as a volume
controller where applicable. Different types can coexist, be rejected by exclusive-insert
rules, or share a bundle. A downstream insert can undo earlier headroom, and delegated gain
can change which stage sees the attenuation. Enabling a non-offloadable effect can also
invalidate offloaded tracks in the reviewed source. Stacking is a separate compatibility and
signal-path experiment, with no safety or loudness advantage established here.
[EffectChain::getInsertIndex_l and setVolume_l][chains] ·
[PlaybackThread effect compatibility and onEffectEnable][threads]

## Visualizer and available measurements

**Public entry to native tap.** The SDK exposes a partial 8-bit mono waveform and quantized
FFT for a supplied positive session, or the output mix with session 0. It requires
`RECORD_AUDIO`, and the SDK also requires `MODIFY_AUDIO_SETTINGS` for the mix. This is a
separate measurement API from inserting a Session 0 DSP effect. The Java API calls JNI
`android_media_visualizer_native_setup`, which creates native `Visualizer` with priority
0 and the requested session. `Visualizer::set` joins the AudioEffect path, and its capture and
meter commands pass through the effect module. AIDL translates those commands to effect
parameters. This is a shared effect handle with configuration and enable behavior, not a
general passive probe of another insert's output.
[Visualizer SDK](https://developer.android.com/reference/android/media/audiofx/Visualizer) ·
[Java API][viz-java] · [JNI setup][viz-jni] · [Native client][viz-client] ·
[AIDL measurement and capture translation][viz-conv]

| Quantity | Reference behavior and limit |
| --- | --- |
| Peak and RMS | The effect computes maximum absolute sample and mean-square across interleaved channel samples per processing buffer. The query takes the largest valid buffered peak and square root of the mean of the per-buffer mean squares. This is an equally weighted buffer average, with no per-channel exposed readings, loudness weighting or reconstruction of true peaks. |
| History and time | Both reviewed implementations keep up to 25 buffer summaries. The 2-second discard check tests staleness since the last update and is distinct from the actual recent-buffer span. Reads do not advance a measurement cursor, and a Bass Noir revision change does not flush the native history. Visualizer waveform capture has separate stall/latency handling. Capture age, meter window, and hardware render completion are different quantities. The public API offers no timestamped per-buffer history, frame alignment or freshness bound. |
| Waveform and FFT | The effect sums/downmixes channels, scales normalized capture per buffer or averages channels in as-played mode, then quantizes/clamps to unsigned 8-bit mono. The native client computes fixed-point FFT on those bytes and scales/quantizes components to fit signed bytes, with special DC and Nyquist slots. Opposite-polarity stereo can cancel, quantization can erase low-level bins, and normalization changes apparent level. Native peak/RMS is computed from input samples before this waveform scaling. |
| Positive peaks | The float path scales by 32,768 into unsigned 16-bit peak storage and references 32,767 for dB conversion. A representable value above nominal full scale can yield a positive API peak while waveform bytes already saturate. Storage and conversion also bound the useful overrange. This supports a digital headroom observation at the tap and cannot diagnose audible clipping or bound later hardware peaks. |

Source symbols are `Visualizer_process` and the legacy command handler, AIDL
`VisualizerContext::process/getMeasure/capture`, and `Visualizer::getFft/doFft`.
[Legacy Visualizer effect][viz-legacy] · [AIDL Visualizer context][viz-aidl] ·
[History constants][viz-constants] · [Native FFT][viz-client]

**Placement and physical records.** In the Phase 0.6 Pixel dumps the positive-session tap was
before DynamicsProcessing and the mix tap was downstream on the tested mixed routes.
AudioFlinger volume delegation is consistent with the roughly 20 dB jump at the upstream
individual tap at 0% Depth while mix and HAL power were nearly flat. The low-level speaker
FFT floor alongside finite native RMS follows the two measurement paths above. Neither source
nor measurements establish this order on every device. AIDL and legacy descriptors can
differ, and matching a descriptor does not identify the transport. On the Spotify A2DP run,
positive nearest-checkpoint readings reached +0.04 and +1.61 dBFS. The later archive review
found one positive reading after returning to 0%, 369 ms after the write, consistent with
retained history without proving its exact cause. The quiet tests verified
fixture capture upstream of the effect and mix meter response downstream. Notification
contamination demonstrated why global readings cannot attribute the response to one player.
[Phase 0.6 signal path](../phase-0/03-android-signal-path.md) ·
[Spotify headroom record](spotify-attachment.md) · [Quiet measurement record](measurement-capability.md) ·
[AOSP descriptor and volume setup][dp-descriptor] · [Volume delegation][chains]

**Direct and offloaded playback.** The reviewed `PlaybackThread::checkEffectCompatibility_l`
rejects ordinary processing effects on direct threads, and `EffectChain::process_l` skips
software processing for offload/mmap. An eligible effect can be hardware- or vendor-backed,
bypassed, or trigger a pipeline transition depending on descriptor and route. Successful
construction or an offload-capable descriptor does not establish visible downstream PCM.
Bluetooth transport offload and compressed audio offload are distinct. No public API was
identified that gives Bass Noir calibrated, downstream, per-session float data on an
ordinary external player. A player can observe its own PCM pipeline. The investigated
fixture-only AudioPlaybackCapture path provided upstream PCM on the Pixel and is not reopened.
[Playback thread compatibility][threads] · [Chain processing][chains] ·
[Fixture capture placement](measurement-capability.md#bounded-public-playback-capture-investigation)

## Practical standalone compatibility

| Model | Assessment |
| --- | --- |
| A · Universal standalone | Unsuitable. Standard discovery is voluntary, public active playback is anonymized, and route, format and OEM applicability differ. |
| B · Compatibility-based standalone | Credible research candidate for a narrower product. A player can cooperate by emitting the standard OPEN/CLOSE contract or launching a compatible panel, with no custom Bass Noir protocol. A fully verified and isolatable production path remains unavailable. |
| C · Player-owned DSP and custom protocol | Plausible under a separate product decision. The player owns the renderer, lifetime and DSP. An authenticated Bass Noir control channel could request settings without constructing the player's effect. No implementation or partner selection follows here. |

**What the standard contract authorizes.** A genuine OPEN is the player's documented request
for an effect controller to apply settings for the reported session. That supplies an intent
to cooperate under the contract. The public broadcast, extras and any delivery identity
supply no native proof that the sender owns that session or can grant exclusive access to its
effects. A result-based launch of a panel provides stronger evidence of an intentional
caller/user interaction, and API 34 sender identity can substantiate direct delivery when
available. Neither binds the supplied number to the native track. System forwarding may
carry system identity, while a stable OEM-selected panel may reduce controller duplication
through its routing. Selection does not reserve the engine or rule out a player-owned or
OEM insert. A manifest receiver can receive eligible targeted delivery. Android 8+ implicit
restrictions affect general manifest registrations, and a context observer requires a live
registration. MusicFX's privileged lifecycle handling does not automatically transfer to a
third-party panel. The tested Pixel observation establishes actual delivery in one version
window. It does not establish panel replacement or durable background delivery.
[AudioEffect SDK](https://developer.android.com/reference/android/media/audiofx/AudioEffect) ·
[MusicFX selector, Android 14](https://android.googlesource.com/platform/packages/apps/MusicFX/+/refs/tags/android-14.0.0_r59/src/com/android/musicfx/Compatibility.java) ·
[AudioService forwarding helper][music-helper] · [Broadcast lifecycle](https://developer.android.com/develop/background-work/background-tasks/broadcasts) ·
[Phase 0.7.3.0 ownership assessment](production-attachment-feasibility.md)

| Risk | Practical mitigation within Model B | Residual boundary |
| --- | --- | --- |
| Malformed, forged or misattributed announcement | Treat extras as untrusted. Validate types, positive ID and expected action. Corroborate a direct identity where available and fail closed when evidence is insufficient. Use explicit panel interactions where supported. Bound and deduplicate state. | Receive time, package checks, user approval and an allowlist are not native ownership proof. A validly formed, misattributed or replayed ID can still be indistinguishable without player cooperation or trusted platform binding. |
| Stale or missing lifecycle signals and ordinary incompatibility | Treat unsupported paths as unavailable, limit the run to a visible lifetime when appropriate and release on route change, loss of control, CLOSE or explicit disengagement. Never silently fall back. | Missing OPEN or CLOSE, reused sessions, route migrations and process loss can prevent reliable coverage or invalidation. A persistent FGS would need a separately justified type and lawful start. |
| Accidental interference with legitimate controllers | Prefer a selected panel where the platform supports it. Use low priority and refuse further writes after loss of control. BassBoost/Equalizer avoid the DynamicsProcessing constructor's configuration writes. | Equal-priority acquisition, reuse, other-type inserts, LVM sharing, volume delegation and partial constructor failure are still possible. Even a read-oriented constructor can change handle arbitration. Release transfers the current state and supplies no automatic rollback. |
| False success | Separate discovery, requested state, native control and applicability. Qualify compatibility by verified player/build, OS/OEM and playback route or format. | A status callback, `hasControl()` or descriptor readback cannot prove audible processing, headroom or whole-chain isolation. |

The materially better public input is a player-initiated result-based panel interaction. It can
support more defensible provenance and a visible lifecycle than passive broadcasts alone.
The shared-engine gap is unchanged. A read-only signal/selection study could test this
improvement without inserting an effect. [AOSP effect arbitration][chains] ·
[Android control panel and sender analysis](production-attachment-feasibility.md#androids-effect-control-panel-architecture)

### Publicly documented products

| Product | Standard path and optional modes | Publicly documented failure and compatibility behavior |
| --- | --- | --- |
| Wavelet | Default relies on players notifying Android that playback is active. Its published list distinguishes commonly supported players, players needing an option, and unsupported ones. Legacy is explicitly optional and manufacturer-dependent. Enhanced session detection is experimental, Android 10+, and uses DUMP with additional setup. | Its troubleshooting docs describe OEM process-management failures, AIDL feature availability differences, Bluetooth/offload and DAC/sample-rate limits, and device-specific clipping. A device notification helps identify the selected route. The docs do not establish automatic conflict isolation or an authorized background model for Bass Noir. [Wavelet settings](https://pittvandewitt.github.io/Wavelet/Settings/) · [Wavelet troubleshooting](https://pittvandewitt.github.io/Wavelet/Troubleshooting/) |
| Poweramp Equalizer | The developer describes standard OPEN/CLOSE with the real session ID, with stable session IDs recommended. Advanced Player Tracking asks for additional permissions. Its admin forum identifies DUMP in that context. Optional Global Equalization depends on firmware and is reported unavailable on recent Pixels. | The developer documents missed startup, restart as a recovery step, Android 15+ pipeline variations and reduced spectral resolution in some modes. Admin troubleshooting also discusses process termination or player streams changing and advises against simultaneous EQ/DVC controllers. No reliable universal background or conflict-avoidance guarantee is documented. [Player developer guidance](https://forum.powerampapp.com/peq-kb/en_us/faq/for-developers-how-to-properly-support-equalization-in-a-player-app-r1/) · [Supported players](https://forum.powerampapp.com/peq-kb/en_us/faq/what-players-are-supported-what-if-player-doesnt-support-equalization-r6/) · [Failure guidance](https://forum.powerampapp.com/peq-kb/en_us/faq/equalizer-doesnt-work-r10/) · [Admin troubleshooting](https://forum.powerampapp.com/topic/27214-issue-poweramp-eq-cutting-out/) |

Esper's technical article provides secondary context and attributes Wavelet's legacy
output-mix behavior to its developer. These public descriptions support the existence of a
compatibility-based product category. They do not establish proprietary implementation
details or prove its behavior under Bass Noir's constraints. Enhanced tracking dependencies
and legacy/global modes do not meet the current requirements. [Esper background](https://www.esper.io/blog/android-equalizer-apps-inconsistent)

## Public capabilities and production requirements

| Requirement | Evidence status | Product decision |
| --- | --- | --- |
| Public effect on a known positive session with no capture dependency | Demonstrated in the controlled fixture and one Spotify window. ADB supplied experimental corroboration, not app-side attachment logic. | Preserve as feasibility evidence. No device, route or player claim follows beyond the recorded setup. |
| Standard player participation and user-facing panel | API-supported, with observed standard announcements. Verified panel selection, direct identity and lifecycle across a narrow compatibility set are plausible. | Research Model B on its own merits. Disclose known unsupported combinations if verified later. |
| Native identity and session ownership | Public receiver can expose delivery identity. Ordinary playback query is anonymized. Public descriptors only enumerate implementations and a native handle exposes control after setup. | Unavailable as an independent guarantee. Package visibility cannot close the gap. [AOSP playback anonymization][anon] |
| Atomic isolated effect installation and rollback | No supported acquire-if-empty, observe-only session chain query, or rollback contract was found. | Block production external attachment under current requirements. Accidental controller interference cannot be treated as an ordinary compatibility disclaimer. |
| Attributable high-fidelity downstream measurement | Positive-session Visualizer has a session scope when the ID is known but lacks fixed post-insert placement, per-channel PCM and sample timestamps. Mix measurements lack attribution. Player-owned PCM observation is plausible within that renderer. | Optional lab data only. Mandatory capture remains out of scope. |
| Native adaptive shaping with headroom and loudness evidence | A source-supported hypothesis, with quiet fixed-profile physical results only. No verified limiter ceiling or program loudness preservation. | Keep default DSP unchanged and defer adaptive control. |
| No ADB, root, privilege, hidden APIs, bypass or silent global fallback | The narrow standard contract itself needs none of these. Enhanced tracking and Session 0 are excluded. | All existing privacy and safety requirements remain in force. |
| Unattended compatibility and recovery | Lifecycle handling and clear user-facing state are possible implementation tasks. Reliable discovery, legal background starts and route applicability depend on the platform and the player. | A foreground-only narrower interaction could be studied. No production service or recovery work is authorized. |

## Offline deterministic PCM proposal

Run algorithms on generated buffers to separate DSP behavior from engine arbitration,
media volume and lossy meters. This is a proposed future research protocol, requiring
review before code or execution. A reference DSP result cannot certify the Pixel or vendor
implementations and cannot establish session ownership or perceived benefit.

| Existing option | What it can answer and what it needs |
| --- | --- |
| AOSP LVM host tests | `EffectBundleTest` and `lvm_benchmark` are host-supported Soong targets using `libbundlewrapper` / `libmusicbundle` and AOSP audio utility/log dependencies. The benchmark is a performance harness. These are useful for wrapper/engine regression and a small float-output extension in an existing AOSP host environment. [Tests][lvm-tests] · [Host defaults][lvm-test-defaults] · [Benchmark][lvm-bench] |
| AOSP LVM raw runner | `lvmtest` accepts raw data and feeds float buffers directly to `LVM_Process`, but its target is device-only and file output is converted to PCM16. The supplied orchestration expects a device and elevated setup. Use its code as a reference for input framing. A float sink would be needed to retain pre-quantization headroom evidence. [Runner][lvm-raw] · [Build target][lvm-tests] · [Existing script][lvm-test-script] |
| DynamicsProcessing or LoudnessEnhancer core | A small future buffered runner could reuse `DPBase/DPFrequency` with Eigen FFT and Android headers/logging, and the separate adaptive compressor core with its math/interpolation helpers. The Effects HAL wrappers also require generated interfaces and queues. This review did not establish a turnkey portable command for either core. [DynamicsProcessing build][dp-build] · [Frequency core][dpf] · [Loudness core][le-drc] |
| Audio Effects HAL VTS | Uses a running AIDL effect service and FMQs with generated input. Existing DynamicsProcessing cases exercise compression threshold, ratio, pre/post-gain, limiter attack/release and link groups. Visualizer VTS checks capture dimensions and scaling with injected buffers. These are test vectors and assertions to reuse. They are not standalone host binaries or checks of a consumer app's pipeline. [DynamicsProcessing VTS][vts-dp] · [Visualizer VTS][vts-viz] · [FMQ helper][vts-helper] |

Start with a host-only smoke case on one pinned implementation in an existing AOSP build
environment if available. Limit the first test to generated 48 kHz float PCM, bypass and
one known effect configuration, and verify chunking, gain, delay and repeatability.
Then compare single bass and mid tones, mixed tones at varied crest factors, calibrated
level steps, impulses and unequal/in-phase/opposing stereo. Record exact parameter updates,
sample rate, channel layout, block/hop sizes, warm-up, output latency and tail. Save input
and float output with checksums. Separate sample peak, oversampled true peak, steady RMS,
band gain, gain trajectory, clipped-sample count and distortion (harmonic and intermodulation
products). Include level-matched comparisons to distinguish tonal emphasis from overall
attenuation. Define tolerances and saturation points before inspecting results. If a core
cannot be built with existing dependencies and a small runner, stop at feasibility review
instead of building a new platform toolchain.

## Review stop and next investigation

1. **Highest-value architecture test, subject to approval.** Use a controlled fixture in a
   non-playback protocol test with a standard panel Activity and observation-only receivers.
   Compare player-initiated result delivery, eligible targeted manifest delivery, implicit runtime
   delivery and attribution across a small predeclared OS matrix. Exercise stale and malformed
   event handling using controlled fixture messages, with zero native effect creation. This can
   narrow Model B's compatibility claims and cannot prove chain isolation.
2. **If ownership behavior would change the product decision**, review the separate idle-fixture
   protocol from Phase 0.7.3.0. Measure same-type reuse, different-type insert outcomes, equal
   priority control and release on the consenting idle session. Keep ordinary attachment
   safeguards intact. Device behavior alone does not create a public isolation contract.
3. **Secondary DSP investigation.** Review the small offline float-buffer trial only when
   further DSP evidence is useful to the architecture decision. Keep physical playback,
   adaptive control, boosted Spotify, production services and partner integration at the gate.

The must-fix production issue is safe session ownership and atomic isolation. Clear unsupported
states, bounded observation and platform-specific qualification are implementable. Retaining
the separate debug lab is appropriate. The remaining choice is a product one. Keep
compatibility-based standalone attachment as a research candidate, preserve the safety
requirements, and withhold production approval. No profile or fallback is selected.

[threads]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/services/audioflinger/Threads.cpp
[chains]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/services/audioflinger/Effects.cpp
[flinger]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/services/audioflinger/AudioFlinger.cpp
[native-client]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libaudioclient/AudioEffect.cpp
[aidl-client]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libaudiohal/impl/EffectHalAidl.cpp
[aidl-factory]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libaudiohal/impl/EffectsFactoryHalAidl.cpp
[ieffect]: https://android.googlesource.com/platform/hardware/interfaces/+/1a56e38edc2f2f6189ef405ee1edce554e15cbc0/audio/aidl/android/hardware/audio/effect/IEffect.aidl
[hidl-effect]: https://android.googlesource.com/platform/hardware/interfaces/+/1a56e38edc2f2f6189ef405ee1edce554e15cbc0/audio/effect/7.0/IEffect.hal
[effect-config]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/data/audio_effects.xml
[aidl-config]: https://android.googlesource.com/platform/hardware/interfaces/+/1a56e38edc2f2f6189ef405ee1edce554e15cbc0/audio/aidl/default/audio_effects_config.xml
[factory]: https://android.googlesource.com/platform/hardware/interfaces/+/1a56e38edc2f2f6189ef405ee1edce554e15cbc0/audio/aidl/default/EffectFactory.cpp
[example-dp]: https://android.googlesource.com/platform/hardware/interfaces/+/1a56e38edc2f2f6189ef405ee1edce554e15cbc0/audio/aidl/default/dynamicProcessing/DynamicsProcessingSw.cpp
[dpf]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/dynamicsproc/dsp/DPFrequency.cpp
[dp-legacy]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/dynamicsproc/EffectDynamicsProcessing.cpp
[dp-aidl]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/dynamicsproc/aidl/DynamicsProcessingContext.cpp
[dp-descriptor]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/dynamicsproc/aidl/DynamicsProcessing.cpp
[dp-framework]: https://android.googlesource.com/platform/frameworks/base/+/1cdfff555f4a21f71ccc978290e2e212e2f8b168/media/java/android/media/audiofx/DynamicsProcessing.java
[dp-build]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/dynamicsproc/Android.bp
[lvm-legacy]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/lvm/wrapper/Bundle/EffectBundle.cpp
[lvm-aidl]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/lvm/wrapper/Aidl/BundleContext.cpp
[lvm-cap]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/lvm/wrapper/Aidl/BundleTypes.h
[lvm-session]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/lvm/wrapper/Aidl/GlobalSession.h
[lvm-process]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/lvm/lib/Bundle/src/LVM_Process.cpp
[dbe]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/lvm/lib/Bass/src/LVDBE_Process.cpp
[dbe-ctl]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/lvm/lib/Bass/src/LVDBE_Control.cpp
[agc]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/lvm/lib/Common/src/AGC_MIX_VOL_2St1Mon_D32_WRA.cpp
[eq]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/lvm/lib/Eq/src/LVEQNB_Process.cpp
[le-legacy]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/loudness/EffectLoudnessEnhancer.cpp
[le-aidl]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/loudness/aidl/LoudnessEnhancerContext.cpp
[le-drc]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/loudness/dsp/core/dynamic_range_compression.cpp
[viz-java]: https://android.googlesource.com/platform/frameworks/base/+/1cdfff555f4a21f71ccc978290e2e212e2f8b168/media/java/android/media/audiofx/Visualizer.java
[viz-jni]: https://android.googlesource.com/platform/frameworks/base/+/1cdfff555f4a21f71ccc978290e2e212e2f8b168/media/jni/audioeffect/android_media_Visualizer.cpp
[viz-client]: https://android.googlesource.com/platform/frameworks/base/+/1cdfff555f4a21f71ccc978290e2e212e2f8b168/media/jni/audioeffect/Visualizer.cpp
[viz-conv]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libaudiohal/impl/effectsAidlConversion/AidlConversionVisualizer.cpp
[viz-legacy]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/visualizer/EffectVisualizer.cpp
[viz-aidl]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/visualizer/aidl/VisualizerContext.cpp
[viz-constants]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/visualizer/aidl/VisualizerContext.h
[music-helper]: https://android.googlesource.com/platform/frameworks/base/+/1cdfff555f4a21f71ccc978290e2e212e2f8b168/services/core/java/com/android/server/audio/MusicFxHelper.java
[anon]: https://android.googlesource.com/platform/frameworks/base/+/1cdfff555f4a21f71ccc978290e2e212e2f8b168/services/core/java/com/android/server/audio/PlaybackActivityMonitor.java
[lvm-tests]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/lvm/tests/Android.bp
[lvm-raw]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/lvm/tests/lvmtest.cpp
[lvm-test-script]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/lvm/tests/build_and_run_all_unit_tests.sh
[lvm-bench]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/lvm/benchmarks/Android.bp
[lvm-test-defaults]: https://android.googlesource.com/platform/frameworks/av/+/e2f098935447ca4945946de5cb69db843fe3f003/media/libeffects/tests/common/Android.bp
[vts-dp]: https://android.googlesource.com/platform/hardware/interfaces/+/1a56e38edc2f2f6189ef405ee1edce554e15cbc0/audio/aidl/vts/VtsHalDynamicsProcessingTest.cpp
[vts-viz]: https://android.googlesource.com/platform/hardware/interfaces/+/1a56e38edc2f2f6189ef405ee1edce554e15cbc0/audio/aidl/vts/VtsHalVisualizerTargetTest.cpp
[vts-helper]: https://android.googlesource.com/platform/hardware/interfaces/+/1a56e38edc2f2f6189ef405ee1edce554e15cbc0/audio/aidl/vts/EffectHelper.h
