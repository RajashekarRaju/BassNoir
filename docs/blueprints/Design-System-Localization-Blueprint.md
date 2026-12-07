# Design system and localization blueprint

Apply the shared Noir typography, palette, spacing, dimensions and motion tokens through
`core:designsystem`. It owns text roles, notices, buttons, menus, percent slider styling,
chrome icons, focus treatment, haptics and the background surface. Dialogs have no
current consumer and are added when a feature needs one. Home owns the 42-path ribbon,
custom Depth track art and Signal Path layout.

```kotlin
NoirText(state.status.resolve(), NoirTextRole.Hero)
NoirNotice(message.resolve(), warning = true)
NoirPrimaryButton(stringResource(R.string.status_disable), onClick = onDisable)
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
remains 28 sp. Onboarding's local progress segments reflect its approved three-stage design, with
Permissions and Ready sharing the final stage. Support art uses SVG-equivalent center-crop scaling;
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
