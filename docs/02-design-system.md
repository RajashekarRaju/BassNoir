# Bass Noir design system

The finalized design remains authoritative. Notification work and future branding scope are tracked
in the [task tracker](TASKS.md); preserve the existing app components and palette.

Bass Noir uses dark plum surfaces, lavender controls, and restrained copper accents. Audiowide
Regular is used for display text, the wordmark, and prominent values. Comfortaa is used for
interface text. Fonts are bundled, and the shared theme selects system fallback for non-Latin
locales.

[NoirTheme.kt](../core/designsystem/src/main/java/com/developersbreach/bassnoir/core/designsystem/NoirTheme.kt)
owns the current color, spacing, shape, and typography values.
The [component catalog](blueprints/Design-System-Localization-Blueprint.md) describes the shared
Compose controls. The [visual index](06-visual-index.md) is a reference for layout and state
identity. Some references use earlier typography and illustrative system chrome.

## Home

- **Living Strings.** A single edge-to-edge ribbon with 42 fine strings, with a centered processing
  status. Keep the established geometry and subdued Dormant appearance. The artwork is procedural
  and does not measure playback. Gate motion by screen lifecycle and reduced-motion preferences.
- **Depth.** A 0–100 preferred-strength control with 15 strings, a marker aligned with the usable
  track, and Natural and Extra deep endpoints. Keep touch, keyboard, accessibility actions, and RTL
  aligned with the visible track. Requested Depth and applied native Depth are separate.
- **Signal Path.** A single read-only row with converging strings, an output icon, a name, and a
  Bluetooth mark when applicable. Keep the accessible name complete when the visible text truncates.
  Multiple and unknown outputs have neutral treatments.

Keep Home's wordmark and Settings button together. The hero remains usable with motion disabled. Onboarding
uses wider decorative artwork, while supporting screens use restrained static ribbons where
appropriate.

## Shared controls

Use the Noir toolbar and forward chevrons, String Accent primary buttons and switches, outlined
secondary buttons, compact setting rows, and shared feedback. A loading ring sits beside the button
label with space for the dimmed strings. Dividers appear between consecutive rows in a group.
Section endings and standalone rows have no trailing divider. The entire switch row exposes one
toggle. Setting rows, switches, and information rows use the shared
`NoirSpacing.RowTextGap` between a title and a nonblank description. Durable failures stay visible
in a notice or status surface.

Use resource-backed text, semantic headings, and a minimum 48 dp touch target for interactive
controls. Check compact windows, landscape, large text, RTL, reduced motion, and actual system
insets. Native permissions, notification surfaces, and the Quick Settings tile follow Android
styling.

## Onboarding refinement

The repository theme and component catalog remain authoritative: preserve bundled Latin display/
interface fonts and String Accent controls. No approved typography/button replacement was found.
All four destinations share one safe-inset, minimum-viewport-height scroll layout. Its top content
anchors are independent of footer action count; oversized text/content increases scroll extent,
not the top anchor position. Compatibility joins Welcome/Ready's expressive art; Permissions keeps
its restrained static art. The decorative support ribbon is static, distinct from Home's animation.
The onboarding-only fit uses a 245-unit envelope (244.83 units including stroke is the conservative
analytic bound), preserving edge-to-edge horizontal geometry, density and palette. Default support
consumers and Home do not opt in. Ready uses READY and three fully highlighted segments with
completion semantics. Permission fixture variants do not establish real platform behavior.

## Native notifications

The owner's five notification references supplied on 2026-12-17 supersede the earlier banner and
thumbnail treatment. Use one plum background over the full app-owned content area, white status and
supporting text, and a restrained ribbon anchored to the bottom. Normal states use lavender; Interrupted
uses copper. No thumbnail, separate artwork panel, animation or measured-signal claim belongs here.
The compact layout is a single-line status to fit Android's restricted height; the explanation and
bottom ribbon are available on expansion. Text remains real, localized, scalable and accessible.

Android owns the outer card, header icon, header background, expansion control, native actions and
Quick Settings tile shape/background. A regular optional notification cannot guarantee the whole
System UI composition shown in an illustration. Do not invent a foreground service, media session,
privileged permission, custom shade or native-looking screenshot to bypass this limit. Disclose the
actual difference using Pixel captures before requesting visual acceptance. Tile activation remains
separately scoped in the tracker.

Reference review must compare composition, background coverage, compact clipping and all five state
palettes, not merely check that an image and correct status text exist. Use the approved notification
state IDs in native evidence; label presentation fixtures and do not claim live audio processing.
Home/support geometry, store ownership, actions, expiry, permission handling and cleanup stay unchanged.
