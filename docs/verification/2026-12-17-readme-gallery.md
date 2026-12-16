# Visual README — 2026-12-17

Added a plum hero containing the actual Dormant and Awakened Home previews, followed by a three-screen
onboarding gallery. The README retains the project goal, under-development notice, debug-only audio
limits, build instructions and license links. It explicitly labels the screenshots as sample UI
states, not playback-compatibility evidence. Notification concept images are not presented as
implemented screenshots.

The selected images and capture provenance are in [the README assets](../../assets/readme/README.md).
The source is the existing `PreviewGalleryCaptureTest` running on the connected, unlocked Pixel 6a,
using the installed debug/test application. The gallery capture passed (one instrumentation test).
System bars were cropped consistently, screenshots resized, and Home screens arranged into the
hero using the project's bundled fonts. No app interface or audio code was changed.

Verification:

- Inspected the five selected source screens and the generated hero for clipping, copy and layout.
- Confirmed the app preference file SHA-256 was identical before/after capture. No audio execution
  service or native effect chains were present before capture; no processing was started by the
  static gallery. Returned the device to regular Bass Noir afterward.
- Repository documentation checks, README Markdown/HTML image references, image decoding and diff
  whitespace checks passed. All images are included in the repository assets, with no external
  image hosting or ignored archive dependency.

No application build, JVM suite or lint run was needed for documentation and image-only changes.
GitHub's hosted rendering was not tested; the layout uses relative images and GitHub-supported
basic HTML. No commits, staging or publishing actions were taken. Task status remains in the
[central tracker](../TASKS.md).
