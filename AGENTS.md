# Agent instructions — Bass Noir v2

Read the README and relevant docs before editing. Follow the
[repository blueprints](docs/blueprints/README.md) when adding or changing feature screens.
Use the [central task tracker](docs/TASKS.md) for priorities, backlog and acceptance status. Update
tracked work and link dated verification evidence there; do not duplicate task status in other guides.
Update affected blueprints and verification checks when changing production architecture.
Run `python3 scripts/check_architecture.py` and `bash gradlew --offline --no-configuration-cache verifyResolvedProjectEdges`
when changing production boundaries. Use Home and Service Status as the compiled references.
Put Koin definitions in the owning module's `di` package. App assembles the graph. Keep State,
Event and applicable Effect contracts in separate feature-root files. Persist only implemented
preferences through `core:datastore`. Enforce request and recovery restrictions in the audio store.
Both preference repository views must share one DataStore. Isolated tests replace both views.
Remembered requests are inert; process startup remains Dormant. Optional notification access is independent of audio eligibility. Request only after an explicit user
action; keep skip available, reconcile Android state on resume, and never treat a false callback as
proof of denial. Native status delivery observes the authoritative PlaybackStore and confirmed
preferences. Keep it silent, optional, dismissible and generation-guarded; it grants no audio
authority or background execution. Preserve its expiry lease and separate delivery error handling.
Use `:app:assembleDebugAndroidTest` for the application suite; avoid assembling unused library test APKs.
Keep the [development guide](docs/04-android.md) and [state contract](docs/03-state-contract.md) current.
Follow the root `.editorconfig` and run `./gradlew ktlintCheck` for Kotlin and Gradle Kotlin changes.

Use the exact state IDs in `design/state-index.json` for
previews and screenshot tests. `home_active`, `home_off` and `home_route_bt_speaker` are the
approved design-direction anchors. Do not replace the hero with a card, a neon mountain, a standard
switch or duplicate status content. Keep the selected Depth and Signal Path concepts; do not revive
Groove/Tension.

Implement in Kotlin + Jetpack Compose. Follow existing project's package/application ID, SDK
configuration and dependency versions; do not create a second app or overwrite working source
blindly. Inspect repository first. Keep feature state in a single reducer/store exposed via
StateFlow; UI, service, notification and tile consume the same authoritative state. Backend
capability testing is a prerequisite to making real effect claims. Start with a fake repository for
previews/tests; production must never silently use the fake.

Production audio attachment remains unavailable. Resolve backend feasibility, permission, and
foreground service requirements before making production effect claims. Gate unsupported behavior
and report the reason. Never request mic, Bluetooth scan/connect, location, accessibility, root, or capture
permissions merely to simulate compatibility. Never claim a specific app/device is enhanced without
evidence. No unverified app allowlist or background start.

Use design assets as visual references, not flat full-screen bitmaps in Compose. Recreate with
Canvas, actual text and accessible controls. Real status and device names are dynamic. Avoid
inventing extra UI, copy or settings; document deviations before merging. The manifest, service
type, build targets and policy review are implementation decisions, not implied by artwork. Preserve
platform ownership of notifications, prompts and tiles.
