# Design system

## Visual language

Dark only. The home screen is the visual master: one edge-to-edge ribbon, centered state text,
Depth, and a single Signal Path row. No subtitle, second waveform, duplicate active label, padded
hero card or framed output card. The strings are fine, quiet, fluid and restrained; no glows, neon
peaks or high saturation. Onboarding uses a full-bleed ribbon where it helps tell the story.
Settings uses text hierarchy, whitespace and hairlines; no distracting decorative background behind
controls. Support pages use a small static ribbon. Native surfaces follow the OS.

| Token      | Value   | Use                         |
|------------|---------|-----------------------------|
| background | #100B15 | Base                        |
| edge       | #0D0A11 | Gradient edge               |
| center     | #1B1021 | Subtle radial glow          |
| text       | #F2EBF4 | Primary                     |
| muted      | #B6A7BF | Secondary                   |
| quiet      | #94839F | Tertiary                    |
| violet     | #C698D9 | Wordmark, selected controls |
| amber      | #DFA47E | Restrained highlight        |
| line       | #372B3E | Hairline dividers           |
| surface    | #211827 | Limited overlays            |
| warning    | #E7B48D | Unavailable/interrupted     |

Reference viewport: 390 × 844 logical units; PNGs 3x. Android uses dp/sp and actual safe insets
rather than hard-coded status bar, gesture area or screenshot height. Reference padding 24–25dp,
compact 18dp, section gaps 20–24dp; control min touch 48dp. Hero is full width inside inset policy;
text never touches edges. At compact widths reduce hero height before hiding functional controls;
make body scrollable on small screens, larger fonts, landscape, keyboard/insets. No clipped copy.
Reference: header 34sp/700; screen titles 23sp/600; hero status 28sp/600; Depth value 35sp/400; body
14–15sp; secondary 12–13sp. Use platform sans or app-approved font; screenshot renderer uses
available Inter/system fallback, no font binaries supplied. Use actual theme colors, not
wallpaper-derived dynamic palette inside app; system areas may be dynamic.

## Living Sound Surface

42 thin paths; stroke 0.65–0.88dp; violet → muted copper → violet. Single ribbon only. Use
normalized geometry from `implementation/VisualGeometry.kt` and `prototype/app.js` as reference.
Center around 43% of hero; phase advances only while active/visible. Depth changes the amplitude,
not the audio measurement. Dormant: flat muted strings, no motion. Awakening: transitional lift,
starting label only. Waiting: optional slow subtle breath (not playback). Unavailable/interrupted:
muted static lines; amber text, no alarm-like flashing. Suggested transition 450–650 ms,
low-frequency phase drift ~0.65 rad/s (tune after profiling); stop animation on background, off, or
reduced motion. In native use a frame loop/Canvas with cached geometry and no per-frame allocation
where practical. Static browser reference snapshots capture one phase. Browser prototype has
simplified active motion and state changes; native transition behavior is specified here, not proven
by the demo.

## Depth

15 fine strings widening left to right, muted remainder, colored portion clipped to marker. One
vertical marker and small dot, not stock thumb. Real Slider or equivalent semantics owns 0–100
integer value, touch, keyboard, TalkBack, focus and RTL direction. Draw art aligned with actual
slider's usable track bounds (including thumb inset); pointer and artwork must agree. Label “Depth”,
current requested percent; ends “Natural” and “Extra deep”. Dormant retains editable preference,
muted colors; fixed-strength backend shows em dash / “Not adjustable” and never fabricates measured
strength. If no adjustable capability known yet allow preference editing, clearly distinguish
desired from actual. No text jumping when value changes: tabular numerals. Do not use percent as dB
or claim linear acoustic effect.

## Signal Path

9 converging strings, 72×48dp artwork, 30dp device icon, name, optional 16dp Bluetooth glyph. One
horizontal row, no card, duplicate labels or selector chevron. Name flexes, wraps to max two lines,
then ellipsis; full accessible name. At compact sizes shrink artwork (54dp) before truncating text.
Unknown/multiple/other use neutral icon and stable layout. Static decorative strings never indicate
signal transmission or verified boost. Onboarding and support use static SVG/Canvas derivatives of
hero, not additional visualizers.

## Accessibility

48dp targets; contrast test actual composited colors (4.5:1 body/3:1 large & nontext where
applicable); text labels and state not color alone; TalkBack announces request checked state, actual
effect status and slider percentage; avoid per-frame announcements. Respect system animation scale
and app/OS accessibility settings; support font scale up to 200% through scrolling/reflow, RTL
(mirror slider progress; not logo), keyboard/switch access, and focus restoration. Never draw core
text into raster art. OS prompt and notification samples are illustrative, not custom replacements.
