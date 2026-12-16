# Public repository documentation — 2026-12-16

The README now introduces the project's goal, clearly states that it is under development,
explains the experimental debug-only audio capability, and gives basic build/documentation links.
Detailed engineering history and acceptance results remain in their existing documents.

The owner explicitly selected Apache 2.0 for the project. Added the full license terms in the root
LICENSE and a project copyright/attribution NOTICE. The license text is the Apache 2.0 portion of
the locally installed Gradle 9.6.0 distribution's LICENSE, without Gradle's separate distribution
dependency inventory. Terms were checked against the
[Apache Software Foundation reference](https://www.apache.org/licenses/LICENSE-2.0).

Added a third-party notice index for the bundled fonts, Gradle wrapper and principal runtime/test/
development dependencies. Font license texts, original copyright notices and in-app third-party
license resources are unchanged. This index does not claim a complete transitive binary-license
audit; the exact redistributed artifacts' own terms and notices still apply.

Verification: local documentation links, tracked/new repository artifact checks and diff whitespace
passed. The README build requirements were checked against the version catalog and Gradle setup.
No runtime, permission, dependency, UI or audio changes were made, so builds/device tests were not
repeated. No repository visibility, publishing, commits or pushes were performed. Task status lives
in the [central tracker](../TASKS.md).
