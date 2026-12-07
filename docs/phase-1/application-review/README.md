# Native application visual review

Android 16 (API 36) Pixel 9 Pro Fold AVD, read-only disposable instance, SwiftShader,
overridden viewport 1080×2400 at density 420 (approximately 411×914 dp), gesture navigation.
These captures are not Pixel 6a evidence. System bars are genuine Android surfaces.

Root PNGs are named destination captures from ApplicationFlowTest: real composables and an isolated
preference graph, with the genuine unavailable production backend. They demonstrate navigation and
presentation, not disk persistence or audio effects. JVM storage and actual MainActivity tests supply
the complementary persistence/recreation checks. The [rendered preview gallery](../preview-gallery/index.html)
includes 32 Home, Depth, Signal Path and Service Status fixtures, including simulated active states.
No screenshot proves device/application enhancement.

## Visual review

Compare the linked captures and gallery renders in the [state checklist](../03-completion-checklist.md)
with the [visual state atlas](../../06-visual-index.md) using the same state IDs. Viewports, system bars
and fonts differ. See the [implementation record](../03-application-review.md) for deliberate visual
and copy differences.

Support artwork now follows the SVG `xMidYMid slice` geometry and small-art cropping; permission
art uses the dormant geometry and palette. Visual review identified and corrected vertically compressed
support artwork.

## Review limits

Screenshots do not establish full-period motion quality, spoken TalkBack order, OEM notification
rendering, physical route changes or input latency. These human/device checks remain pending.
Native notification permission and live notification atlas examples are withheld because no current
production service needs them. Compatibility “verified” is suppressed without eligible-session
evidence. Settings automation remains visibly unavailable. Active tiles remain backend-gated.

Verification logs below distinguish passing suites from incomplete emulator performance trials.

## Actual platform checks

`native/` records genuine unavailable Home/tile, the AlreadyAdded system callback, native notification
settings and optimized-release Home. These are separate from fixture screenshots. The shorter
Unavailable subtitle follows the approved tile wording and avoids the long-label truncation exposed
by the first system capture. Long press opened Quick Settings setup; returning from Android settings
reconciled actual blocked access. No notification permission was requested or live notification posted.

The optimized release used real DataStore for first launch and process restoration; its locally signed
installation was for this disposable emulator only. Debug was restored after verification. Settings
preferences-off and limited captures in this directory also come from real native controls.

The disposable read-only AVD was closed after verification. Rebuild/install from source for interactive
review; the captured evidence remains available here. No existing physical-device installation changed.
