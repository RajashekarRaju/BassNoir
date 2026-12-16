# Design system and localization blueprint

Apply the shared Noir typography, palette, spacing, dimensions and motion tokens through
`core:designsystem`. It owns text roles, notices, buttons, percent slider styling,
chrome icons, focus treatment, haptics and the background surface. The shared dialog is used for
About licenses. Selection and snackbar components are reviewable in the debug gallery. Home owns the 42-path ribbon,
custom Depth track art and Signal Path layout.

```kotlin
NoirText(text = state.status.resolve(), role = NoirTextRole.Hero)
NoirNotice(message = message.resolve(), warning = true)
NoirPrimaryButton(label = stringResource(R.string.status_disable), onClick = onDisable)
```

Use feature-local resources for specific screen labels and accessibility templates.
Common playback labels and errors belong to `core:ui`. Resource IDs use their owning
feature or shared role prefix. External device names are data. Resolve and format at the
UI boundary with the Android configuration locale.

```kotlin
val requested = depthText(depth)
val description = stringResource(R.string.depth_requested_percent, requested)
NoirPercentSlider(depth, label, description, onChange) { fraction ->
    DepthTrack(fraction, active)
}
```

`depthText` uses locale-aware percent formatting. The shared Depth number styles the
locale's percent glyph. Preserve source resources for accessibility. The architecture
scanner checks selected call sites and Material imports. Lint and visual review cover
additional copy and behavior. No placeholder locales.

The shared support layout pins Back/title above a scrollable body. Shared setting rows, switches,
information rows and the static ribbon consume Noir tokens; features own their content, icons and
illustration composition. Static ribbon paths are cached per size. Onboarding permission art uses
the dormant palette. Notification/tile copy is app-owned because app owns their platform adapters.
Upstream license texts are non-translatable resources split below Android's string-pool limit;
feature-authored titles/actions remain translatable. No synthetic translations are included.

Support Headline (35 sp) and Lead (15 sp) are distinct shared roles; Home's accepted Hero role
remains 28 sp. Onboarding uses the shared three-segment indicator: Welcome, Compatibility and Permissions select
one segment; Ready lights all segments and announces completion without a fourth number.
Onboarding opts into a stroke-inclusive vertical ribbon envelope; other support artwork retains its scaling;
Home's optimized Living Strings renderer is separate and unchanged.

`app/src/debug/.../preview/AppPreviewGallery.kt` provides extra consolidated Studio wrappers over
feature-owned debug fixtures. Existing previews stay in their owning modules. Keep exact atlas IDs,
label simulated laboratory groups separately, and add each central wrapper to PreviewGalleryCase.
`check_preview_gallery.py` verifies wrapper/catalogue metadata; PreviewGalleryRenderTest executes
all cases. Debug fixture exports never become production dependencies or Koin registrations.

Every module owning Studio previews declares both `ui-tooling-preview` and `ui-tooling` using
`debugImplementation`. The annotation artifact alone compiles previews but cannot supply
`ComposeViewAdapter` to that module's layoutlib classpath. App dependencies do not flow backwards
into feature modules. Run `verifyPreviewRuntimeClasspaths` to verify each owner's resolved debug
renderer and its release exclusion; app-level native render tests do not cover this requirement.

## Shared component catalog

| Component                                                                         | Design and behavior                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                      |
|-----------------------------------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `NoirText`, `NoirWordmark`, `NoirDepthValue`                                      | Bundled Audiowide Regular for display roles, and Comfortaa 400, 500 and 600 for interface text. System fonts serve non-Latin locales, with Android glyph fallback for individual missing characters.                                                                                                                                                                                                                                                                                                                     |
| `NoirToolbar`, `NoirBackButton`                       | Full RTL-aware back arrow, pinned support headers. Forward rows use a mirrored chevron.                                                                                                                                                                                                                                                                                                                                                                                       |
| `NoirPrimaryButton`, `NoirSecondaryButton`                                        | Three violet-to-copper strings rise from the bottom edge into the trailing edge and clip to the filled primary shape. The primary outline appears on focus. Loading keeps dimmed strings and adds an indicator, and disabled removes the strings. Secondary uses a fine outline.                                                                                                                                                                                                                                         |
| `NoirSettingRow`, `NoirSettingSwitch`, `NoirInformationRow`, `NoirSectionHeading` | Compact leading icons, wrapped descriptions and aligned trailing controls. Enable a row divider only when another row follows in the same group. Section headings include a trailing rule. The entire switch row is one toggle. The wide plum pill clips three strings behind the thumb. Only On has a bright ribbon and a faint outline. Off and Disabled have subdued strings and solid muted thumbs. Verify all three states against the right-hand switch reference and mirror the thumb and ribbon together in RTL. |
| `NoirNotice`, `NoirSnackbar`, `NoirDialog`                                        | Durable warnings stay in feature state. About licenses use the shared scrollable dialog. The gallery illustrates the transient feedback surface without adding production events.                                                                                                                                                                                                                                                                                                                                        |
| `NoirProgress`, `NoirStepIndicator`, `NoirLoadingIndicator`, `NoirPercentSlider`  | Shared progress indicators. Onboarding has separate markers, with only the current step at full emphasis and its text carrying the step description. Home's feature-owned Depth track geometry remains authoritative.                                                                                                                                                                                                                                                                                                    |
| `NoirCheckbox`, `NoirRadio`, `NoirChoiceChip`                                     | Shared selection styles with native Compose semantics. The debug gallery illustrates states without adding user settings.                                                                                                                                                                                                                                                                                                                                                                                                |

When reviewing a button change, compare the native full-width onboarding action and a compact
support action against the button reference. Check that the strings meet both edges, stay clear
of the label, and mirror in RTL. In the component gallery, verify that loading places the progress
ring immediately after the label in reading order, clear of the trailing strings, with a stable
button size. The disabled variant removes the strings.

Keep approved full-screen IDs in `AppPreviewGallery`. `NoirComponentGallery` provides independent,
debug-only component samples, including focused, pressed, selected, disabled, loading and feedback
states. Use native captures alongside the presets when approving visual changes.
See the [design system](../02-design-system.md) and [visual state atlas](../06-visual-index.md)
for layout and state references.

Native notification adapters share `NoirNotificationStyle` in app and cached static
`NoirNotificationArtwork` in the design system. Native title/body extras and platform actions remain
authoritative; the compact/expanded RemoteViews layouts render them on a reference-style content surface.
It introduces no store or permission decisions. Use light text only on the app-owned dark surface; retain native
semantics and native action/header ownership. Never represent the ribbon as measured playback. Home rendering remains independent.
