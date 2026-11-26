# Android signal path and measurement

## Native ordering

The device exposed the following effect descriptors on both routes. The names and flags below
come from the dumps, while the public API documents session targeting and effect connection modes.

| Effect              | Implementation UUID                    | Device flags                                                              |
|---------------------|----------------------------------------|---------------------------------------------------------------------------|
| Visualizer          | `b27271d9-64d6-413c-b316-80005ad09008` | `0x00400008`, INSERT, FIRST, no volume management, offloadable descriptor |
| Dynamics Processing | `e0e6539b-1781-7261-676f-6d7573696340` | `0x00000050`, INSERT, LAST, implements volume control                     |

| Experiment           | App-owned positive session                 | Session 0                              |
|----------------------|--------------------------------------------|----------------------------------------|
| ORIGINAL or REVERSED | Individual Visualizer                      | Global Visualizer → DynamicsProcessing |
| INDIVIDUAL           | Individual Visualizer → DynamicsProcessing | Global Visualizer                      |

Audio policy corroborates the enabled effects, session IDs and output routing. The app-owned
INDIVIDUAL session was 39393 on Bluetooth and 40241 on speaker. Reversing Java initialization
changed effect creation order while the native chain order remained the same. On these runs both
effects are INSERT effects. An insert preference refers to position within an insert chain and is
distinct from the POST_PROC connection type. The Visualizer descriptor’s offloadable flag does
not demonstrate post-effect visibility on offloaded
playback. [Dump index](../../research-evidence/phase-0/raw-diagnostic-archive.md#automated-runs) ·
[Android AudioEffect connection modes](https://developer.android.com/reference/android/media/audiofx/AudioEffect)

The AOSP legacy DynamicsProcessing descriptor matches the device UUID and flags. The AOSP AIDL
reference also describes a LAST insert with volume control. Android’s public API specifies
session targeting, while the observed native placement is device and implementation evidence.
The matching descriptors alone do not identify the device’s effect transport.
[AOSP legacy descriptor](https://android.googlesource.com/platform/frameworks/av/+/refs/heads/master/media/libeffects/dynamicsproc/EffectDynamicsProcessing.cpp#54) ·
[AOSP AIDL descriptor](https://android.googlesource.com/platform/frameworks/av/+/refs/heads/main/media/libeffects/dynamicsproc/aidl/DynamicsProcessing.cpp#198)

## Volume delegation and the 20 dB jump

**Device-verified.** On speaker at INDIVIDUAL Awakened 0%, the individual tap’s native peak rose
20.000 dB, native RMS rose 19.970 dB, waveform RMS rose 20.052 dB, and native FFT bass rose
19.821 dB. Global native RMS moved −0.007 dB, waveform RMS moved −0.017 dB, and the 1,000 ms HAL
power history remained near −40.2 dB. The same app-owned session remained active. Both channels
read back zero input and band gains, Pre-EQ disabled, and limiter disabled. The jump persisted
through 50%, 100% and the second Awakened 0% step, and disappeared on return to Dormant. The
Bluetooth individual tap stayed essentially flat, and its dump showed 0 dB port volume.
The speaker dump recorded `G db` and `PortVol dB` at −20 with client L/R gain at 0 dB.
[Run log and native dump landmarks](../../research-evidence/phase-0/raw-diagnostic-archive.md#automated-runs)

**Source-verified mechanism.** AudioFlinger can pass track volume to an enabled effect-chain
volume controller and use the returned gains in the upstream mixer. AOSP’s matching
DynamicsProcessing implementation stores the requested volume as its own per-channel output gain
and returns unity to the mixer. The framework-delegated output gain and the app-configured input
gain are
independent. [AudioFlinger mixer](https://android.googlesource.com/platform/frameworks/av/+/refs/heads/main/services/audioflinger/Threads.cpp#6145) ·
[AudioFlinger effect-chain handling](https://android.googlesource.com/platform/frameworks/av/+/26965db50a617f69bdefca0d7533796c80374f2c/services/audioflinger/Effects.cpp#1723) ·
[AOSP DynamicsProcessing volume command](https://android.googlesource.com/platform/frameworks/av/+/refs/heads/master/media/libeffects/dynamicsproc/EffectDynamicsProcessing.cpp#555)

**Strong inference for this device.** With DynamicsProcessing off, the mixer applies roughly
−20 dB before the individual tap. With DynamicsProcessing on, the individual Visualizer is still
in the same slot but receives the unattenuated tone. The attenuation is applied within
DynamicsProcessing downstream of that tap, so the global reading stays near its old level at
0% Depth. The unity-gain replay below matches the awakened individual waveform checksums. The
exact device-native volume command and reply were not recorded. Treat this mechanism as a strong
explanation for the measured device, not a contract for other devices.

## Visualizer measurement limits

- Android documents an 8-bit mono waveform, signed-byte FFT components, native peak/RMS
  measurements and a Session 0 output-mix capture. It does not guarantee a post-DSP observation
  point. The global mix can contain other playback, and native peak/RMS describes the full band at
  the tap. The API requires `RECORD_AUDIO` for
  visualization. [Android Visualizer API](https://developer.android.com/reference/android/media/audiofx/Visualizer)
- The probe uses two distinct instances and buffers, reads back AS_PLAYED, and uses the real
  bin spacing. Its poll-time check bounds separation between API calls. The API does not provide
  sample timestamps to prove exact alignment between the two captures. The three-second rolling
  values use linear power. Smoothing and averaging improve readability and cannot restore lost
  resolution. The display labels the two sources by session
  scope. [Spectrum monitor](../../app/src/main/java/com/developersbreach/bassnoir/feasibility/visualization/AudioSpectrumMonitor.kt) ·
  [Measurement window](../../app/src/main/java/com/developersbreach/bassnoir/feasibility/diagnostics/BassMeasurementWindow.kt)
- In AOSP the native FFT runs on the same 8-bit waveform capture path and stores the resulting
  components as signed bytes. A separately requested waveform frame can start at a different
  phase. Native peak/RMS is computed from effect input samples before waveform quantization
  in the reference implementation. Its agreement with the half-amplitude control supports its
  use for testing broadband
  level. [AOSP FFT](https://android.googlesource.com/platform/frameworks/base/+/ee50d90e9d41c877bed65fdfd39240c8693f57b4/media/jni/audioeffect/Visualizer.cpp) ·
  [AOSP Visualizer input and capture](https://android.googlesource.com/platform/frameworks/av/+/ffede69924118c5454484164fd590b3474cc716a/media/libeffects/visualizer/aidl/VisualizerContext.cpp#250)

## 8-bit quantization reproduction

The test’s 937.500 Hz reference is exactly bin 20 at 48 kHz and 1,024 samples. At −20 dB
track attenuation the generated reference’s unquantized peak is about 0.38 of an 8-bit sample
code at full PCM amplitude, and 0.19 at half amplitude. The combined full waveform uses five codes,
and the half waveform three. Nonlinear rounding of the composite signal can move energy into or
out of the weak reference
bin. [AOSP unsigned conversion](https://android.googlesource.com/platform/system/media/+/refs/heads/master/audio_utils/include/audio_utils/primitives.h)

**Reproduced.** The following replay uses the generated PCM16 tone, approximates the speaker’s
rounded −20 dB track gain with a factor of 0.10005, applies the AOSP float-to-unsigned-8-bit
rounding, and measures bin 20. For each settled PCM control step, all five logged waveform CRC32
values match at each tap after allowing a circular offset of the 1,024-sample period. For
INDIVIDUAL Awakened 0%, all six logged individual-tap checksums match the unity-gain version.
The fitted gain is a replay parameter and does not imply an exact device gain readback.

| Speaker case    | Reference before 8-bit conversion (dBFS) | After conversion and logged reference (dBFS) |
|-----------------|-----------------------------------------:|---------------------------------------------:|
| PCM_FULL        |                     approximately −50.45 |                                      −54.188 |
| PCM_HALF        |                     approximately −56.47 |                                      −51.761 |
| Half minus full |                                    −6.02 |                                       +2.427 |

Run this from the repository root with Python 3. The script reads the preserved log and
regenerates samples in memory. The archive contains captured metrics and checksums rather than
waveform samples.

```python
from hashlib import sha256
import math
from pathlib import Path
import re
from zlib import crc32

root = Path("research-evidence/phase-0")
relative = Path(
    "runs/mobile-speaker/2026-11-26/afc8c19b-02a6-48c0-991f-fa73930cb4d3/bassnoir-diag.log"
)
raw = (root / relative).read_bytes()
manifest = dict(
    (path, digest)
    for digest, path in (
        line.split("  ", 1) for line in (root / "SHA256SUMS").read_text().splitlines()
    )
)
assert sha256(raw).hexdigest() == manifest[relative.as_posix()]
rows = [dict(re.findall(r"(\w+)=(\S+)", line)) for line in raw.decode().splitlines()]
size = 1024
tones = [(1, 0.08), (2, 0.09), (4, 0.06), (20, 0.03)]

for experiment, step, pcm_gain, track_gain, sources, expected in (
    ("PCM_FULL", "1", 1.0, 0.10005, ("individual", "global"), 5),
    ("PCM_HALF", "1", 0.5, 0.10005, ("individual", "global"), 5),
    ("INDIVIDUAL", "2", 1.0, 1.0, ("individual",), 6),
):
    tone = [
        sum(a * math.sin(math.tau * i * k / size) for k, a in tones)
        for i in range(size)
    ]
    pcm16 = [math.floor(value * pcm_gain * 32767 + 0.5) for value in tone]
    captured = bytes(
        math.floor(value / 32768 * track_gain * 128 + 128.5) for value in pcm16
    )
    rotations = {crc32(captured[i:] + captured[:i]) for i in range(size)}
    coefficient = sum(
        ((value - 128) / 128) * complex(
            math.cos(math.tau * i * 20 / size), -math.sin(math.tau * i * 20 / size)
        )
        for i, value in enumerate(captured)
    )
    reference = 20 * math.log10(2 * abs(coefficient) / size)
    for source in sources:
        checksums = [
            int(row["waveform_crc32"], 16)
            for row in rows
            if row.get("experiment_id") == experiment
            and row.get("step_id") == step
            and row.get("source") == source
            and row.get("waveform_reference_dbfs", "-") != "-"
        ]
        assert len(checksums) == expected and set(checksums) <= rotations
        print(experiment, source, len(checksums), len(set(captured)), f"{reference:.3f} dBFS")
```

This reproduces the observed direction and level of the weak bin during the effect-disabled control.
The same speaker capture limitation prevents separating real 937.500 Hz response from quantization
error at positive Depth. A valid low-level frequency measurement would require a stronger reference
or a higher-resolution observation point with independently verified placement.
