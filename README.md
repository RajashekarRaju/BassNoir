# Bass Noir

**Sound, with more depth.**

![Bass Noir preview: Dormant and Awakened Home screens with Living Strings, Depth and Signal Path.](assets/readme/hero.png)

Bass Noir is an Android app exploring a simple, focused way to shape the low end of your music.
The goal is to bring bass enhancement to supported playback with a few clear controls: tap the
strings to awaken, adjust Depth, and return to Dormant to turn enhancement off.

Built with Kotlin and Jetpack Compose, the interface uses animated strings, a dark theme and
visible audio status to keep the experience straightforward.

## Under development

**Bass Noir is actively under development and is not ready for general use.**

Real audio processing is experimental and available only in debug builds. Compatibility depends
on Android, the device and the music app. Session discovery and recovery after forced termination
still have known limitations. Release builds currently do not enable audio enhancement.

See the [task tracker](docs/TASKS.md) for current work and known issues.

## A look inside

Living Strings give the interface its character. Depth sets your preferred strength, and Signal
Path shows your current output. Onboarding explains compatibility and optional access before Home.

<p align="center">
  <img src="assets/readme/onboard_welcome.png" width="30%" alt="Welcome preview: Sound, with more depth, with the Living Strings artwork." />
  &nbsp;
  <img src="assets/readme/onboard_compatibility.png" width="30%" alt="Compatibility preview explaining Android and playback limitations." />
  &nbsp;
  <img src="assets/readme/onboard_ready.png" width="30%" alt="Ready preview: Make it yours, with a Get started action." />
</p>

<p align="center"><em>Welcome &nbsp; · &nbsp; Compatibility &nbsp; · &nbsp; Ready</em></p>

These are current Compose previews captured on a Pixel 6a. The Awakened state and output names
use sample data; screenshots illustrate the interface, not verified playback compatibility.
[Image details](assets/readme/README.md).

## Build

The app supports Android 12 and newer (API 31+). Install Android SDK Platform 37, open the project
in Android Studio and use the checked-in Gradle wrapper and configured Java toolchain.

```sh
./gradlew :app:assembleDebug
```

For real-device setup and verification, follow the [development guide](docs/04-android.md).

## Project documentation

- [Architecture and module conventions](docs/blueprints/README.md)
- [Design system](docs/02-design-system.md)
- [Playback state and recovery](docs/03-state-contract.md)

## Licenses

Bass Noir is licensed under the [Apache License 2.0](LICENSE).
Bundled fonts and third-party components retain their own licenses; see
[third-party notices](THIRD_PARTY_NOTICES.md) and [NOTICE](NOTICE).
