# Product module scaffold blueprint

`app` initializes Koin, supplies Android Context and the unavailable runtime backend, and
registers destinations. Feature modules depend on core contracts. They do not depend on
the app or sibling features. The catalog owns Android, Kotlin and dependency versions.

| Owner | Current responsibilities |
| --- | --- |
| `core:audio` | Evidence reducer, shared store, request policy, backend interface and Koin bindings |
| `core:datastore` | Preferred Depth repository, DataStore singleton, storage failures |
| `core:navigation` | Typed route transitions and destination ViewModel owners |
| `core:designsystem` | Style tokens, roles and shared controls |
| `core:ui` | Shared resource and localized presentation mappings |
| `feature:home`, `feature:servicestatus` | Destination adapter, screen and presentation contract |
| `app/src/debug` | Guarded diagnostics and its Koin bindings |
| `session-fixture` | Independent research fixture and existing authorization tests |

Put a new service provider in its owning module's `di` package. Stateless helpers stay
plain Kotlin. Declare project dependencies in `gradle/module-boundaries.json` and keep the
resolved graph acyclic. Review a new module only when it has an implemented consumer.
Use `implementation` unless a type is part of the module's public boundary.

```kotlin
// core/audio build dependencies expose the preference contract used by PlaybackStore.
api(project(":core:datastore"))
implementation(libs.koin.core)
```

Preserve variant-specific manifests, existing test launch paths, application identity,
and private evidence. Verify both the resolved Gradle graph and the actual APK. Neither
the architecture source scan nor a successful compile proves release exclusion.
