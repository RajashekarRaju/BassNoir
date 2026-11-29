# UI feature screen blueprint

Keep the ViewModel, State, Event and separately named mapper at the feature package root.
Keep navigation adapters and stateless screens under `screen`, and move distinctive
rendering into feature-owned components only when it improves readability. An Effect gets
its own file when a destination has an implemented effect. The two current destinations
have none.

```text
feature/home/src/main/java/com/developersbreach/bassnoir/feature/home/
  HomeState.kt
  HomeEvent.kt
  HomeStateMapper.kt
  HomeViewModel.kt
  di/HomeModule.kt
  screen/HomeRoute.kt
  screen/HomeScreen.kt
  components/DepthControl.kt
  components/SignalPath.kt
  rendering/LivingStrings.kt
```

The route observes the injected ViewModel's state with lifecycle awareness and converts
presentation navigation into a host callback. The renderer receives immutable state and
events. Local scroll, focus, menu visibility and animation state are appropriate. Store
writes, recovery decisions and data transformations belong to the ViewModel or its mapper.

```kotlin
@Composable
fun HomeRoute(viewModel: HomeViewModel, motion: Boolean, navigate: (NoirRoute) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HomeScreen(state, motion) { event ->
        when (event) {
            HomeEvent.OpenServiceStatus -> navigate(NoirRoute.ServiceStatus)
            HomeEvent.ToggleRequest, is HomeEvent.ChangeDepth -> viewModel.onEvent(event)
        }
    }
}
```

Use Noir components and resource-backed text. Home owns Living Strings and its track art.
Use a pure screen preview with fixture state. Verify labels, focus and gestures with
Compose. Capture app content with the exact approved Home IDs to detect visual drift.
