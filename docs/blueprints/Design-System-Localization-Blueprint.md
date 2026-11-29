# Design system and localization blueprint

Status: Reviewed for Phase 1.2.1. See the phase record for verification and open work.

## Shared implementation

`core:designsystem` ships the Noir theme, backdrop, icon button, primary button and notice.
The two screens reuse these roles and standard Material Text for typography. `core:ui`
provides typed text resource IDs, route labels and shared playback messages. Per-feature
resources own their screen copy and accessibility templates. Preserve the current localized
resource formatting for Depth and the established device-name data boundary. Home continues
to own its glyphs, Living Strings, Depth track, layout and Signal Path art.

## Use When

Adding a reusable control, theme token, copy, accessibility label, resource, screen layout or visual
state.

## Good Existing Examples

Phase 1.2 `NoirTheme.kt`, `NoirColors`, `NoirSpacing`, `NoirMotion`, Home ribbon artwork, native
screenshots and the approved design atlas. Preserve these as the visual source of truth rather than
substituting generic Material defaults.

## Expected Files And Module Placement

```text
core/designsystem/.../theme/NoirTheme.kt
core/designsystem/.../tokens/NoirColors.kt
core/designsystem/.../tokens/NoirTypography.kt
core/designsystem/.../tokens/NoirSpacing.kt
core/designsystem/.../tokens/NoirMotion.kt
core/designsystem/.../components/NoirText.kt
core/designsystem/.../components/NoirButton.kt
core/designsystem/.../components/NoirNotice.kt
core/designsystem/.../components/NoirTopBar.kt
core/designsystem/.../components/NoirSettingsRow.kt  # when needed
core/designsystem/src/main/res/values/strings.xml     # common copy only
feature/home/src/main/res/values/strings.xml
feature/servicestatus/src/main/res/values/strings.xml
```

Use actual existing token names where possible. Only add shared components with real usage. Keep
Living Strings, Home-specific Depth visuals and Signal Path in feature/home until genuine reuse
exists. Shared components expose semantic roles rather than raw Material parameters.

## Ownership Boundaries

Design system owns dark theme, common styling, typography, controls, reusable icons, accessible
interaction primitives and motion tokens. Feature owns screen layout and domain-dependent rendering
choices. No playback/navigation dependency in design system. Compose layout, gestures, drawing and
resource lookup are allowed in UI. Do not wrap every Compose layout primitive; centralize duplicated
styled Material controls instead. Do not create local fonts, ad hoc gradients or duplicated padding
systems for common roles. Unique artwork can use feature-owned tokens and geometry.

## State/Data Flow

Mapper emits semantic models (notice severity, status tone, label resource, enabled and disabled
reasons); screen passes data to reusable components. Design system decides how to visually render a
role, not what audio status is true. Example API:

```kotlin
@Composable
fun NoirPrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    // One approved implementation of colors, shape, typography, touch target.
    // Material Button usage lives here, not in every feature.
}
```

Illustrative only: implement with current approved tokens and verify visual parity. Feature resolves
`UiText.Resource` with `stringResource(id, *args.toTypedArray())` in composition; resolve literal
external device names as data. Use feature-owned accessible content descriptions and semantics;
decorative icons may have null descriptions.

## Mapper Placement

Feature mappers choose localized resource IDs and structured arguments; avoid string concatenation
and formatting with a fixed English locale. Format percentages/numbers using current locale at UI
resolution boundary or injected formatter. Use plural resources where counts affect grammar. Domain
failures and routes carry no user copy. Design system owns generic reusable label resources only,
not feature messaging.

## DI Ownership

Theme and components receive values through parameters/theme composition; do not inject services.
Preview host supplies theme and fixture state. App owns system bar and edge-to-edge setup.

## Error Handling

Centralize visual presentation primitives for inline warning, critical notice, actionable message
and snackbar/dialog when justified. Feature decides severity and recovery action; design system
supplies contrast, touch target and semantics. No color-only communication. Missing translations
fall back to base resources; avoid runtime lookup by arbitrary string key. Keep externally supplied
device labels and authored copy separate.

## Tests

Resource completeness and lint; check no hardcoded copy in features (including semantics); sample
pseudo-locales `en-XA` and `ar-XB` when available, RTL, font scaling, landscape, compact and
standard sizes; TalkBack labels/reading order, contrast, reduced motion and touch targets. Preview
approved Home IDs plus meaningful failure states. Confirm screenshots on same viewport and density.
Actual translations are deferred until supplied/reviewed; no empty locale folders or fabricated
translations.

## Verification

Review current screenshot baseline, migrate existing resources without copy/design drift, run
debug/optimized release and lint, inspect resource merge and per-module resource references. Enable
appropriate resource lint and non-transitive R behavior consistent with existing build. Preserve
visual baseline and performance, including stopped background animation. Record human checks not
executed.

## Anti-Patterns

Hardcoded user text/semantics; translated strings in Kotlin; raw `%` formatting insensitive to
locale; repeated Material styling; generic design system with playback logic; moving all feature art
into shared components; duplicate tokens; replacing the approved identity to simplify
modularization.

## Related Guards

The architecture script checks duplicate main string ownership. Lint, the native preview captures
and the Compose accessibility checks cover additional behavior. There is no general styled
Material import or resource-prefix scanner.
