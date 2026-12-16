# Navigation blueprint

`core:navigation` owns `NoirRoute`, route transition policy, and destination ViewModel
store owners. App owns Compose registration and the saveable typed route stack. The
activity-scoped `DestinationModels` ViewModel retains those owners across recreation.
Popping clears the departed scope. Home remains alive while Service Status is visible.

```kotlin
val restored = NoirNavigation.restore(savedRouteNames, onboardingComplete)
val next = NoirNavigation.push(restored, target)
// Back drops the last entry and clears that destination's owner and saveable UI state.
```

The host resolves scoped feature ViewModels through
`koinViewModel<HomeViewModel>(viewModelStoreOwner = models.owner(NoirRoute.Home))`.
System and toolbar Back pop the same actual caller stack. Feature routes emit typed destinations and
never import destination implementations from another feature.

Test pure transitions and the recreated activity. The host does not need another navigation framework. An external route must never grant audio
authority or replay an activation.

Welcome → OnboardingCompatibility → Permissions → Ready precedes Home. A successful persisted
completion replaces the whole onboarding stack with Home; forward policy alone cannot enter Home.
Returning launches never replay a remembered enhancement request. Restoration validates enum
names, the correct root and each transition; obsolete/invalid stacks fall back safely.
Home overflow opens Settings, Service Status or About. Settings opens its supporting destinations;
Compatibility and native Details open Service Status. Revisiting a destination pops to its existing
entry. The activity consumes native requests after navigation, allowing repeated native entry
without replaying the original intent after recreation. Tile long press opens Home → Settings →
QuickSettings; notification Details opens Home → ServiceStatus. These inputs grant no audio authority.
