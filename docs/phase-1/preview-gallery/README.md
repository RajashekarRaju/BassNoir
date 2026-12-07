# Consolidated preview gallery

Open [the rendered gallery](index.html) for all 54 entries, with screen/state/group filtering.
It can be opened as a local file, or served with:

```sh
python3 -m http.server 8781 --bind 127.0.0.1 --directory docs/phase-1/preview-gallery
```

For Android Studio, open
[AppPreviewGallery.kt](../../../app/src/debug/java/com/developersbreach/bassnoir/preview/AppPreviewGallery.kt),
select the **debug** variant, then **Split** or **Design**, and show all preview groups.
The individual feature previews are retained. The central file adds grouped, named wrappers over the
same feature-owned fixtures: 43 distinct application design states, two additional Service Status
variants and nine explicitly simulated laboratory views. Home's overflow is available through its
interactive preview; Android-owned permission/notification/tile surfaces are not replaced with Compose
imitations. No production screen, dependency graph or navigation destination was added.

Feature-local Studio previews also require their own debug renderer dependency. All eight feature
modules declare `debugImplementation(libs.androidx.compose.ui.tooling)` alongside the annotation
artifact. After changing these dependencies, sync Gradle and refresh the preview in the debug variant.
`bash gradlew --offline --no-configuration-cache verifyPreviewRuntimeClasspaths` checks every
preview-owning module independently, including renderer exclusion from release.

All gallery content is debug-only, stateless or locally simulated, without production Koin resolution,
DataStore access, native effects or audio playback. Public debug fixture entry points allow app-level
composition without feature-to-feature dependencies. The gallery is excluded from optimized release.

## Rendering verification

`PreviewGalleryRenderTest` executes every central case using the same composable as its Studio
wrapper, at 390×844 dp (Depth: 390×300; Signal Path: 390×160). It checks visible pixel output and
captures an image for each case. All **54 entries passed** on the Android 16 disposable emulator.
This is native rendering evidence; Android Studio's layoutlib UI was not remotely driven.
The connected physical device was not used. Laboratory renders use only their existing fake backend.

- [Render test result](render-results.txt).
- [Per-entry success log](rendered-cases.txt).
- Browser gallery: 54 cards, 54 images decoded, zero broken images; filtering checked.
- `python3 scripts/check_preview_gallery.py`: 54 matching Studio wrappers, viewports and approved IDs.
- Debug, app instrumentation and optimized release builds passed.
- Architecture scan and APK debug/release exclusion checks passed.

The displayed WebP images are review copies of the test's native PNG captures, resized to 585 pixels
wide. The render test retains the original PNGs in the emulator app's `files/preview-gallery` directory.
They can be regenerated without changing application behavior. The disposable emulator was closed
after verification; its test data does not persist.
