# Navigation blueprint

`core:navigation` owns `NoirRoute`, route transition policy, and destination ViewModel
store owners. App owns Compose registration and the saveable current route. The
activity-scoped `DestinationModels` ViewModel retains those owners across recreation.
Popping clears the departed scope. Home remains alive while Service Status is visible.

```kotlin
object NoirNavigation {
    fun navigate(current: NoirRoute, target: NoirRoute): NoirRoute =
        if (target.parent == current) target else current

    fun back(current: NoirRoute): NoirRoute? = current.parent
}
```

The host resolves scoped feature ViewModels through
`koinViewModel<HomeViewModel>(viewModelStoreOwner = models.owner(NoirRoute.Home))`.
System and toolbar Back use the same policy. Feature routes emit typed destinations and
never import destination implementations from another feature.

Test pure transitions and the recreated activity. No external links or navigation
framework are required by this graph. An external route must never grant audio
authority or replay an activation.
