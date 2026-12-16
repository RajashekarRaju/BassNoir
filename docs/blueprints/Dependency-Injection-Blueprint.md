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
            dataStoreModule(), audioModule(), navigationModule(),
            homeModule(), serviceStatusModule(), onboardingModule(), settingsModule(),
            notificationsModule(), quicksettingsModule(), compatibilityModule(), aboutModule(), appModule(),
        )
        modules(variantModules() + overrides)
    }
```

Keep platform composition and resolving references at entry points. Renderers and
stateless helpers have no Koin dependency. For an isolated test pass
`listOf(module { single<PlaybackBackend> { fakeBackend }; single<DepthPreferencesRepository> { fakeDepth }; single<AppPreferencesRepository> { fakeApp } })`
when those dependencies need replacing. Close the graph when finished. Never change the
process production binding for a preview. Check unique singleton identity and destination
scope recreation in `KoinGraphTest` and the production navigation test.

Onboarding's module uses `parametersOf(step)` for each destination-owned instance. App also
binds actual package `AboutMetadata`, LaunchViewModel and ExpectedMediaOutput. Android tile and
receiver entry points resolve the same process PlaybackStore; no feature or composable acts as a
service locator. Native presentation builders and pure mappers require no injectable wrapper.

The app backend definition delegates variant construction through its `di` package. Release creates
`UnavailablePlaybackBackend`; debug creates `SessionPlaybackBackend` with its variant-owned process AudioExecutionHost. The app
assembly delegates to a variant DI factory; only the debug module registers the execution host.
Activity visibility crosses a variant boundary that is inert in release. Both feed the one
process store. This does not require Koin definition overrides or a feature-specific store. Keep
experimental adapters in the debug source set and verify their absence from the release APK.

Onboarding's native permission reader and settings opener are stateless Activity boundary helpers
in app, supplied to the feature route as callbacks. The route owns the ActivityResult launcher and
resume observation; the destination ViewModel owns history persistence, policy and acknowledged
actions. Native tests replace both preference views and the backend in their isolated test graph.

Native notification delivery is an app-owned platform adapter behind the feature:notifications
NotificationsDelivery port. App owns its Main process scope, Android sink and coordinator bindings;
the coordinator receives PlaybackStore.state and the shared preferences repository by constructor.
Start it at MainActivity, never in feature composables or preview graphs. Close its scope and
observer with the graph. Settings observes only the port; platform receivers resolve the same
process store/coordinator at their entry point. Isolated rendering tests start an isolated publisher
explicitly and replace both preference views plus the backend. They never replace the real process
binding or authorize an audio session.

Native execution is app-owned platform code. Its service and Stop receiver resolve the same process
store at entry points; neither holds another playback state. SessionPlaybackBackend owns native
handles, transient player claims and the monitoring loop, and is closed with its graph. The service
owns only execution notification/lifetime and a route-observation client. HomeViewModel decides when
monitoring access is needed; HomeRoute owns the native launcher and resume snapshot. Backend permission
checks remain mandatory even when the UI has checked access. Keep native failures typed in core:audio.
The debug backend owns its fatal-exception guard registration and restores the previous handler on
close only if it still owns the registration. Do not install it from a feature or replace Android's
fatal handling. This guard is not another store or a background activation entry point.
