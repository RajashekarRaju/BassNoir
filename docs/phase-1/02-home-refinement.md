# Phase 1.2 · Home and Living Strings

## Visual review

The [comparison sheet](home-review/comparison.png) shows the approved artwork, Pixel 6a before,
and Pixel 6a after in each row. The originals below retain the native system bars. Both Pixel
sets were captured at 1080 × 2400 px, about 411 × 914 dp, with font scale 1.0 and gesture
navigation. The before build was `5abf2f3`. The debug preview host fixes the ribbon phase and
supplies the named routes. These captures depict simulated backend states.

| State | Approved | Pixel before | Pixel after |
| --- | --- | --- | --- |
| `home_active` | [Reference](../../design/screens/home/home_active.png) | [Before](home-review/before/home_active.png) | [After](home-review/after/home_active.png) |
| `home_off` | [Reference](../../design/screens/home/home_off.png) | [Before](home-review/before/home_off.png) | [After](home-review/after/home_off.png) |
| `home_route_bt_speaker` | [Reference](../../design/screens/home/home_route_bt_speaker.png) | [Before](home-review/before/home_route_bt_speaker.png) | [After](home-review/after/home_route_bt_speaker.png) |

Reviewed the three approved PNGs, original string artwork, visual atlas, state index, SVGs,
token JSON, prototype CSS and geometry, and the Kotlin reference.

| Area | Comparison and decision |
| --- | --- |
| Wordmark and type | Android's system sans produces a slightly narrower, heavier raster than the browser reference. Kept the 34 sp two-color wordmark and 28 sp status, with slightly more open letter spacing. The Depth number keeps tabular digits and a smaller percent sign. |
| Backdrop | Phase 1.1 used one centered radial gradient. The new ellipse follows the prototype's higher glow, with its quieter Dormant background. The backdrop blends during state changes. |
| Hero | The Phase 1.1 silhouette was already close. Retained all 42 paths, 196 samples per path, 0.65–0.88 dp strokes, reference spread, violet–copper–violet gradient and per-string opacity. Native aspect ratio affects how the envelope stretches. |
| Alignment and balance | The Pixel's taller viewport had a larger blank lower section than the approved 390 × 844 artwork. Bounded extra space is distributed through the hero and the gaps around Depth and Signal Path. Compact and landscape views compress the art and scroll. Larger text receives additional room in the hero. |
| Depth | Restored the approved muted violet for the unselected strings while Awakened, and retained the quieter Dormant treatment. The marker occupies the Material slider's measured usable track, including thumb inset and RTL mirroring. |
| Signal Path | Kept nine converging strings, one icon and one name, with a Bluetooth glyph where applicable. The name uses the reference's muted white and a medium weight. The smaller artwork on compact screens protects room for the name. |
| System bars | Real status and navigation insets follow Android, with light icons on the dark backdrop. The clock, system icons and gesture handle are device-owned. The short action hint in the artwork remains represented by the single toggle and its accessible request state, as agreed in Phase 1.1. |

## Motion, Depth, and state

The procedural ribbon retains its last phase when it leaves Awakened and eases the envelope
from that shape over 550 ms. It avoids the old phase reset and the abrupt muted-to-violet
gradient change. The three wave frequencies share a 40π-radian period, about 193 seconds at
0.65 rad/s. JVM checks compare every anchor sample against the reference and the wrapped
geometry against the equivalent unwrapped phase. The effect uses the requested Depth to bend
the artwork. The animation has no audio input.

The slider retains Material touch, keyboard and accessibility behavior. It has a visible
keyboard focus indicator and a requested-percentage announcement. Bounds trigger one segment
tick when entered. The fixed presentation shows an em dash and “Not adjustable” with no range
action. Signal Path reports expected output and exposes the full name to accessibility,
including when the visible name is truncated.

Phase 1.1 used the off request as an immediate Dormant result. Phase 1.2 keeps the switch
unchecked when off is requested and shows “Turning off…” until the current generation reports
detached and disabled. Failed cleanup shows “Interrupted” with the reason in Service status.
Stale reports still cannot revive a disabled request. The state contract and acceptance
checklist now cover this case explicitly.

## Measurement method

The debug instrumentation samples Android window FrameMetrics after a 1.6-second warm-up,
over four seconds of steady drift and three roughly 650 ms finger-equivalent Depth drags.
The harness records draw and total frame time, deadline misses and coarse process-wide ART
bytes allocated. The allocation counter includes the rest of the process and can advance in
batches. The timing sample is a debug-build comparison on this handset. [Android FrameMetrics](https://developer.android.com/reference/android/view/FrameMetrics)

Living Strings now calculates the X terms once and factors per-row trigonometry out of the
point loop. Paths, coordinate storage, gradient brushes and stroke widths are reused within the
drawing cache. Phase and requested Depth are read inside drawing. Depth reuses its 15 paths and
reads the slider marker position in the draw pass. The frame clock is scoped to a resumed
Awakened Home and suspends at system animation scale zero.

### Pixel 6a results

Measured on Android 17 with the same preview route, resolution and test sequence.

| Window | Build | Frames | Draw p50 / p95 | Total p50 / p95 | Deadline misses | ART bytes allocated | Composition changes applied |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Steady Awakened | Before | 239 | 4.91 / 5.62 ms | 45.26 / 46.74 ms | 1 | 524,288 | 0 |
| Steady Awakened | After | 241 | 1.63 / 1.96 ms | 29.02 / 30.40 ms | 0 | 557,056 | 0 |
| Depth drag | Before | 135 | 5.52 / 10.42 ms | 44.97 / 46.93 ms | 0 | 2,236,416 | 64 |
| Depth drag | After | 129 | 1.63 / 6.39 ms | 44.82 / 47.91 ms | 1 | 1,777,664 | 64 |

Steady drift submitted about 60 frames per second with no composition changes in either build.
The largest measured gains were in draw time. Process-wide allocations during steady drift
remained within one ART counter increment. Depth drag also had lower sampled allocations.
The after build submitted zero settled Home frames during a 1.2-second background window and
a four-second reduced-motion window. The Pixel's original animation scale was restored.
End-to-end timing varied between runs, so this is a handset-specific sample.

## Accessibility and responsive checks

- The Pixel's Android accessibility tree exposed a checked request control, a SeekBar for Depth,
  and a read-only expected-route node. Physical taps reached a requested quarter-track value,
  toggled the request, and navigated through Service status. The request and actual result stayed
  independent. Tapping the rendered bounds was verified separately from the larger semantic bounds.
- The 65% marker rendered centered near x=678 px in the 1080 px Awakened capture. The reference
  calculation using the actual content padding and the 8 dp thumb yields x≈679 px.
- Using opaque foreground colors and backgrounds sampled from the PNGs, the Awakened and Dormant
  text measured approximately 16.0:1 and 8.2:1. Depth labels measured 8.6:1, muted route text and
  marker at least 5.3:1 against the sampled dark background, and white status icons about
  19.4:1. The thin decorative paths are separate from the marker and labels.
- Compose viewport tests use 320, 360, 390, 412 and 600 dp portrait widths and an 844 × 390 dp
  landscape layout, with 100%, 130% and 200% font scales. They exercise scroll reachability and the
  full semantic name. Compact routing can truncate long visual names after two lines.
- The accessibility tree and Compose semantics were exercised. A spoken TalkBack walkthrough
  and tactile testing with the Pixel in hand remain open. The loop seam was checked numerically
  across all paths, with on-device sampling of steady motion. An uninterrupted full-period
  visual review remains open.

## Verification

- Debug, optimized release, debug instrumentation, and fixture debug APKs built. App debug/release
  and fixture lint reported zero errors. Passed 78 app JVM tests, 6 fixture JVM tests and 18 host tests.
- Pixel 6a verified both native screenshot sets, physical Home interaction, launcher access,
  steady drift, Depth drags, background suspension, and system reduced motion.
- Android 17's test runtime lacks the hidden InputManager method used by the existing Espresso
  version. The read-only Android 16 emulator was the fallback for the Compose interaction suite
  and release installation, keeping the Pixel's debug research install available. All 10 Compose
  checks passed, including Activity recreation, route previews, cleanup states, focus and RTL,
  endpoint haptics, and large-text layout. The optimized release passed native interaction
  smoke tests with gesture navigation and with three-button navigation.
- APK manifest and DEX inspection confirmed release has only the production launcher and excludes
  the simulated backend, diagnostic activity, Spotify attachment, external session observer,
  projection service and provenance activity. The native production runtime continued to
  report Unavailable on request. The UI verification did not invoke playback or attachment.

For repeat captures, build the two debug APKs and run `HomeReviewCaptureTest` with
`-e captureHome true`. The test writes the three exact state IDs to `files/home-review` in the
target app. The opt-in `HomeRenderingProfileTest` accepts `-e profileHome motion` or
`-e profileHome reduced` and emits the samples with tag `BassNoirHomeProfile`.
