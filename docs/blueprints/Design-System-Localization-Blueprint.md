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
