# Bass Noir design system

The finalized design remains authoritative for the current development milestone. Notification UI
polish (BN-005) and a logo/color revamp (BN-006) are parked in the [task tracker](TASKS.md); they are
separate future work, not permission to change the current components or palette.

Bass Noir uses dark plum surfaces, lavender controls, and restrained copper accents. Audiowide
Regular is used for display text, the wordmark, and prominent values. Comfortaa is used for
interface text. Fonts are bundled, and the shared theme selects system fallback for non-Latin
locales.

[NoirTheme.kt](../core/designsystem/src/main/java/com/developersbreach/bassnoir/core/designsystem/NoirTheme.kt)
owns the current color, spacing, shape, and typography values.
The [component catalog](blueprints/Design-System-Localization-Blueprint.md) describes the shared
Compose controls. The [visual state atlas](06-visual-index.md) is a reference for layout and state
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
