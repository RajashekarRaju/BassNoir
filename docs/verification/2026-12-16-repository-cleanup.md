# Repository cleanup verification — 2026-12-16

The working tree was clean at the start of this pass, based on commit
`8cf4f7a` (Update docs). Earlier cleanup had already reduced tracked content to authored source,
documentation and tooling, with review exports in ignored local archives. This pass preserves those
archives and the existing finalized UI, audio implementation, diagnostic lanes and release gate.
The [central tracker](../TASKS.md) owns task status.

## Changes

- Ignore Python bytecode/cache output so ordinary script execution cannot clutter the working tree.
- Add [check_repository.py](../../scripts/check_repository.py) and five regression cases. The check
  rejects tracked generated/private artifacts and inline local Markdown links that are missing,
  leave the repository or depend on ignored work archives. It ignores fenced examples, remote URLs
  and fragment-only links. It does not check remote availability, reference-style links or anchors.
- Run the repository check in CI and document it with the other development commands.
- Standardize the remaining documentation label below. No source files or APIs were renamed.

| Previous term                   | Canonical term                  | Classification / affected document                                    |
|---------------------------------|---------------------------------|-----------------------------------------------------------------------|
| Visual state atlas              | Visual index                    | Safe label normalization in the design-system guide; target unchanged |
| Dormant / Awakened              | Dormant / Awakened              | Intentional domain terms retained                                     |
| Player claim / native ownership | Player claim / native ownership | Intentional trust distinction retained                                |

No migration is required: tooling/CI wiring precedes the documented command; the label-only change
does not affect consumers. Historical Spotify diagnostic names, REFERENCE parameters, all native
safeguards and build dependencies remain unchanged. No local files, SDK configuration, evidence,
build caches or diagnostic tools were deleted. No Git history or index mutation was performed.

## Verification

Executed from the repository root:

```sh
python3 -B scripts/check_repository.py
python3 -B scripts/check_architecture.py
python3 -B scripts/check_preview_gallery.py
python3 -B -m unittest discover -s scripts
bash gradlew --offline --no-configuration-cache ktlintCheck testDebugUnitTest \
  :app:lintDebug :app:lintRelease :app:assembleDebug :app:assembleDebugAndroidTest \
  :app:assembleRelease verifyResolvedProjectEdges verifyPreviewRuntimeClasspaths
git diff --check
```

The packaged APKs were also inspected with `check_release_boundaries.py`, using the local SDK's
`aapt2`, debug APK and unsigned optimized release APK. The result passed: debug markers/permissions
are present where expected and excluded from release, including the crash guard/native backend.

| Check                                             | Result                                                  |
|---------------------------------------------------|---------------------------------------------------------|
| Repository inline local links / tracked artifacts | Passed; new files also checked before handoff           |
| Script tests                                      | 50 passed, including five new repository checks         |
| JVM tests                                         | 171 passed across 41 suites; zero failures/errors/skips |
| Architecture / direct project edges               | Passed                                                  |
| Gallery / preview runtime isolation               | 54 approved gallery entries; all preview owners passed  |
| Kotlin formatting                                 | Passed                                                  |
| Debug and release lint                            | Passed, with existing warnings                          |
| Debug / application test / optimized release APKs | Built successfully                                      |
| Packaged debug/release isolation                  | Passed                                                  |
| Diff whitespace                                   | Passed                                                  |

The first Gradle attempt was blocked by sandbox access to the existing wrapper-cache lock. The
same offline command passed using approved cache access: 1,166 tasks, 27 executed, 1,139 up-to-date.
Gradle reports deprecated features incompatible with Gradle 10; no dependency/toolchain upgrade
was attempted. Up-to-date task results are not represented as a fresh device execution.

No runtime source changed and no device test was run during this cleanup. The
[development baseline record](2026-12-16-development-baseline.md) remains the dated device evidence;
this pass neither fixes the known hard-kill/discovery limitations nor completes screen-off testing.
Local evidence archives are not transferred by a fresh clone; their availability must not be assumed
on another machine. Changes from this cleanup are left uncommitted for the owner.
