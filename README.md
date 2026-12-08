# Bass Noir — v2 replacement design and implementation handoff

**25 November 2026 · Design baseline for Android / Kotlin / Jetpack Compose**

Start here. This package supersedes the earlier visual and product handoff; it is not a replacement
for an existing Android source tree. Review the new decisions and keep any working source code until
migrated. The original handoff did not include an APK or tested audio engine. The repository now contains the application and a separate guarded diagnostic laboratory; production external attachment remains unavailable.

## Read in this order

1. [AGENTS.md](AGENTS.md) — instructions for implementation agents.
2. [Product and navigation](docs/01-product.md) — scope, screens, and flows.
3. [Design system](docs/02-design-system.md) — reusable visual language, layout, animation and
   accessibility.
4. [State contract](docs/03-state-contract.md) — independent state axes and transitions.
5. [Android implementation](docs/04-android.md) — technical gates and platform API sources.
6. [Acceptance tests](docs/05-acceptance.md) — implementation and device verification checklist.
7. [Visual state atlas](docs/06-visual-index.md) — every PNG with state ID and link.
8. [Decisions and open issues](docs/07-decisions.md) — explicit assumptions, removed/deferred items
   and blockers.

The [Phase 0 research record](docs/phase-0/README.md) documents the feasibility work completed
after this handoff. It includes engine evaluations, measured results, reproduction instructions,
and the diagnostic evidence index.

The [Phase 0.7 discovery research](docs/phase-0.7/README.md) covers public Android signals for
observing external playback and audio effect session announcements.

The [Phase 1.1 foundation](docs/phase-1/01-production-foundation.md) records the production UI
architecture, screen sequence and debug diagnostic entry point. The
[Phase 1.2 Home review](docs/phase-1/02-home-refinement.md) contains the Pixel 6a comparisons,
motion findings and verification. The
[Phase 1.2.1 architecture record](docs/phase-1/02-architecture-modularization.md) and
[repository blueprints](docs/blueprints/README.md) describe the module and feature conventions. The
[Phase 1.2.2 finalization record](docs/phase-1/02-architecture-finalization.md) covers Koin,
preferred Depth storage, domain recovery and verification.

## Visual files

- `design/screens/`: 45 full-screen state examples, 1170 × 2532 px (390 × 844 logical units, 3x).
- `design/components/`: 17 independent Depth and Signal Path state images.
- `design/state-index.json`: machine-readable mapping between states and images.
- `design/reference/original-string-reference.png`: original user-provided style reference, not the
  approved final layout; do not restore its subtitle or focus border.
- `design/assets/`: reusable SVG strings/icons, design tokens; see design system.
- `prototype/index.html`: local, self-contained directory-based browser prototype. Open after
  extracting, keep CSS/JS next to it. Choose any state from the catalog, tap hero, adjust Depth and
  explore screens. This is a visual demo, not an actual Android engine or persistence
  implementation.
- `implementation/`: preview renderer and Kotlin state/geometry reference (not a compiled Android
  module).

All product names and status-bar/system settings in the visuals are illustrative, not actual device
data. The approved home is reconstructed from the transcript's interactive design rather than a
pixel-identical export from its original runtime. Other screens are proposed v2 designs, ready for
review. Native system surfaces vary by Android version and OEM.

## Remaining Phase 1 application review

The [application implementation record](docs/phase-1/03-application-review.md) and
[62-state coverage checklist](docs/phase-1/03-completion-checklist.md) describe the
Phase 1.3–1.6 extension, its native capability gates and verification limits. No public release or
production external audio attachment is authorized. The diagnostic laboratory remains debug-only.

## All screen previews

Open [AppPreviewGallery.kt](app/src/debug/java/com/developersbreach/bassnoir/preview/AppPreviewGallery.kt)
in Android Studio's debug variant, or use the [searchable rendered gallery](docs/phase-1/preview-gallery/index.html).
[Gallery instructions and render verification](docs/phase-1/preview-gallery/README.md) cover all 54 entries.

## Kotlin style checks

The root `.editorconfig` sets the shared Kotlin style for source, test, preview and Gradle scripts.
Run `./gradlew ktlintCheck` to enforce ktlint and the Bass Noir source checks. CI runs the same
command. `./gradlew ktlintFormat` applies automatic fixes from both checks. Converting an expression
body with an inferred return type still requires choosing the type in source. Use the Gradle check
as the final authority because Android Studio can wrap calls differently.

- Use explicit imports for qualified references in source. Leave a blank line between package and
  imports. Use import aliases for collisions.
  The check rejects wildcard and unused imports.
- Leave one blank line after the opening brace of a nonempty class or object. Start enum classes,
  sealed classes, interfaces and companion objects directly with their first member. Use one blank line between
  functions and start each function body directly with its first statement.
- Start an initializer, named argument value, or reassignment on the line with its assignment
  operator when the first line fits. Use block bodies for all named functions. Declare the return
  type and return the value explicitly for functions that return a value.
- Put each declared parameter on its own line, even for a single item. Keep short call arguments
  inline when they fit. Once a call wraps, put one argument per line. Align the closing parenthesis
  and use a trailing comma for multiline lists. Named arguments are enforced where the checker can
  identify a direct Kotlin call to a repository function or constructor and determine its parameter
  names. Java calls, indirect calls, varargs and unresolved overloads retain positional arguments.
