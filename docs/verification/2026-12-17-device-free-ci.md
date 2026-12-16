# Device-free CI — 2026-12-17

Replaced the style-only workflow with [CI](../../.github/workflows/ci.yml). One workflow contains
two independent jobs: Python tests/static checks and Kotlin style/JVM tests/dependency checks.
It runs on pushes, pull requests and manual dispatch. Superseded runs on the same ref are cancelled;
repository permissions are read-only. JVM XML/HTML reports are uploaded even when tests fail.

The JVM job uses the existing Java 21 toolchain setup and Gradle wrapper, with the Android compile
SDK selected from the version catalog. SDK tools support compilation only. The Gradle invocation
uses `--continue` so a style failure does not suppress unrelated unit tests. The `test` task selects
all configured local unit-test tasks across modules (currently debug variants).

No emulator, system image, instrumentation, Android integration, Compose rendering/capture or
device test task is configured. The preview check inspects source/state identifiers only.

Local verification:

- `ktlintCheck test verifyResolvedProjectEdges verifyPreviewRuntimeClasspaths` passed offline with
  configuration cache disabled. Existing Gradle deprecation warnings remain. Tasks can reuse local
  up-to-date outputs; JVM reports contain 171 tests in 41 suites, with zero failures/errors/skips.
- Python unittest discovery: 50 passed. Architecture, preview catalog and repository checks passed.
- Inspected the Gradle dry-run task graph: no AndroidTest, connected, install, managed-device or
  emulator tasks. Workflow YAML parses; local documentation links and diff whitespace pass.

The exact Linux-hosted Actions execution, SDK download and report upload have not yet run. These
changes remain uncommitted on ci for the owner to commit and push. No application code or dependency
versions changed. Task status is in the [central tracker](../TASKS.md).

## First hosted run — SDK package correction

The [PR run](https://github.com/RajashekarRaju/BassNoir/actions/runs/49893496001)
passed Python/static checks but failed during SDK provisioning, before Gradle or JVM tests ran:
`Failed to find package 'platforms;android-37'`. The push run failed at the same step.

Root cause: the workflow synthesized an SDK Manager package name from Gradle's numeric compile SDK.
The actual published/installed package is `platforms;android-37.0`. Added `compileSdkPackage` to the
version catalog and made the installer use it verbatim, keeping compileSdk/targetSdk unchanged.
The SDK catalog listing and installed package.xml both confirm the `.0` identifier. Running
`sdkmanager 'platforms;android-37.0'` locally returned success (the package was already installed).

The initial validation gap was testing Gradle with an already-provisioned SDK, without validating
the new provisioning command. The development guide now requires checking the exact package against
the published catalog. A regression test executes the real workflow's Python installer with a mocked
SDK process, verifies the exact package ID and ensures install failures propagate. It needs no SDK
or device; the Python suite now has 51 passing tests.

The corrected local Gradle invocation passed: Kotlin style, configured JVM tests and both dependency
checks (321 tasks executed). Architecture, preview, repository, YAML and whitespace checks passed.
The corrected workflow must still be committed/pushed by the owner for hosted validation. A successful
local SDK resolution is not a fresh Linux SDK install or a passing hosted JVM job. No device tests,
application SDK-level changes, commits or pushes were performed for this correction.
