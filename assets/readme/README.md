# README images

Captured on 2026-12-17 from the repository's debug Compose gallery on a Pixel 6a (1080 × 2400,
Android API 37). These are rendered app previews with static sample state, not design mockups or
evidence that a named output/music app is enhanced. No audio processing was started for capture.

| Image                                                  | Source state ID            | Treatment                                                                        |
|--------------------------------------------------------|----------------------------|----------------------------------------------------------------------------------|
| [home_active.png](home_active.png)                     | `home_active`              | System bars cropped; resized to 540 px wide                                      |
| [home_off.png](home_off.png)                           | `home_off`                 | Same crop and resize                                                             |
| [onboard_welcome.png](onboard_welcome.png)             | `onboard_welcome`          | Same crop and resize                                                             |
| [onboard_compatibility.png](onboard_compatibility.png) | `onboard_compatibility`    | Same crop and resize                                                             |
| [onboard_ready.png](onboard_ready.png)                 | `onboard_ready`            | Same crop and resize                                                             |
| [hero.png](hero.png)                                   | `home_off` + `home_active` | Screens arranged on a plum background with rounded frames and project typography |

Only system bars are removed: the source crop is 1080 × 2205 at x=0, y=132. App content, controls
and copy are preserved. The hero uses the project's bundled Audiowide and Comfortaa fonts; their
licenses are listed in [third-party notices](../../THIRD_PARTY_NOTICES.md).

To refresh the source captures, use the existing application test APK on an unlocked development
device with no active Bass Noir processing:

```sh
adb shell am instrument -w -r \
  -e class com.developersbreach.bassnoir.production.ui.PreviewGalleryCaptureTest \
  com.developersbreach.bassnoir.test/androidx.test.runner.AndroidJUnitRunner
adb exec-out run-as com.developersbreach.bassnoir \
  tar -cf - files/screen-exports > /tmp/bass-noir-previews.tar
```

Use the stable state IDs from the [visual index](../../docs/06-visual-index.md). Keep local raw
exports outside the repository; this folder holds only the selected public images. New captures
should be inspected before replacing them, especially if device dimensions or system insets change.
