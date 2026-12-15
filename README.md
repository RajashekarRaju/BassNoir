# Bass Noir

Bass Noir is a dark-only Android app for exploring bass enhancement. Home brings together Living
Strings, a preferred Depth control, and Signal Path, which displays the media output Android expects
to use.

**Current status:** The application UI is implemented. Production audio enhancement is unavailable
in this build. Depth sets a preference, and Signal Path describes the expected output. The debug build also supports a supervised, ADB-assisted Spotify experiment through regular Home;
see the [development guide](docs/04-android.md#supervised-spotify-through-regular-home-debug-only).
Simulated processing states remain available in debug previews.

Onboarding includes optional Android notification permission and settings recovery, independently
of audio availability. After setup, optional live status notifications follow the same playback store
as Home, show selected Depth when enabled, and offer Details and a guarded Disable action.
Notifications neither activate enhancement nor keep audio processing alive in the background.

The app includes first-run onboarding, Home, Settings, Notifications, Quick Settings setup, Audio
compatibility, Service status, and About. The debug build includes a separate diagnostic laboratory.

## Build and run

Open the repository in Android Studio and install Android SDK Platform 37. The app supports Android
12 and newer (API 31+). Use the checked-in Gradle wrapper and the configured Gradle daemon JDK.

```sh
./gradlew :app:assembleDebug
```

Select the `app` run configuration and launch **Bass Noir** on a device or emulator. For an
optimized release APK, run `./gradlew :app:assembleRelease`. The release APK is unsigned unless
signing is supplied separately.

## Review the UI

Open
the [Compose screen gallery](app/src/debug/java/com/developersbreach/bassnoir/preview/AppPreviewGallery.kt)
or
the [shared component gallery](app/src/debug/java/com/developersbreach/bassnoir/preview/NoirComponentGallery.kt)
in Android Studio with the debug variant selected. The [visual state atlas](docs/06-visual-index.md)
links the original design references. Current screenshots can be regenerated from the previews or a
live build.

## Contribute

- [Android development and verification](docs/04-android.md)
- [Design system](docs/02-design-system.md)
- [Playback and preference state contract](docs/03-state-contract.md)
- [Architecture blueprints](docs/blueprints/README.md)
- [Repository guidance](AGENTS.md)
