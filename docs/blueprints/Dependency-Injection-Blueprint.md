# Dependency injection blueprint

Koin 4.1.1 uses the DSL without compiler plugins. Every owner providing bindings has a
`di` package. App constructs one application-owned Koin context and imports fresh modules. Fresh definitions keep isolated test graphs from sharing singleton factories.
`KoinIsolatedContext` supplies it to the UI without global lookups. Guarded diagnostics
are registered only in the debug variant.

```kotlin
fun homeModule() = module {
    viewModel { HomeViewModel(get()) }
}
```

Use constructor injection for backend, store, repository and ViewModel. PlaybackStore,
backend, DataStore and preferences repository are process singletons. The audio coroutine scope belongs to the process. Koin ViewModel factories are resolved through
the destination owners in `core:navigation`. A diagnostic factory takes one typed
activity input and keeps its state local to that activity.

```kotlin
internal fun createBassNoirGraph(context: Context, overrides: List<Module> = emptyList()) =
    koinApplication {
        allowOverride(overrides.isNotEmpty())
        modules(
            module { single<Context> { context.applicationContext } },
            dataStoreModule(), audioModule(), navigationModule(), homeModule(), serviceStatusModule(), appModule(),
        )
        modules(variantModules() + overrides)
    }
```

Keep platform composition and resolving references at entry points. Renderers and
stateless helpers have no Koin dependency. For an isolated test pass
`listOf(module { single<PlaybackBackend> { fakeBackend }; single<DepthPreferencesRepository> { fakePrefs } })`
when those dependencies need replacing. Close the graph when finished. Never change the
process production binding for a preview. Check unique singleton identity and destination
scope recreation in `KoinGraphTest` and the production navigation test.
