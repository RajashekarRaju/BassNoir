# Phase 1 remaining application implementation

Starting checkout: `894558b` on `ui`, accepted implementation/verification `8ecd405` / `4386d4a`.
User requested no commits; all milestones remain working-tree changes. Existing ignore/work files are preserved.

## Contract and sequence

Preserve one process PlaybackStore, existing navigation owners, module-owned Koin and one preferences file.
Correct initialization before new consumers. Requests await a successful preference read; explicit edits win, including the temporary default. Read retry never replaces corruption. Gesture completion flushes the final Depth through the serialized writer.

Then extend typed preferences atomically, implement onboarding, navigation, support modules, native notification/tile boundaries and expected-route observation, followed by visual/accessibility/performance checks.
No external attachment, processing FGS, audio experiments or automatic authorization.

Rejected alternatives: a second settings store (duplicate authority), automatic corruption reset (discards valid values), per-feature Material styling (visual drift), independent native request state (bypasses recovery).

## Verification checkpoints

1. Foundation: storage/reducer regressions, architecture scanner fixtures, module-edge verification.
2. Onboarding/storage: first/returning launch, completion write failure, concurrency, recreation and Back.
3. Destinations: mapper/ViewModel tests, isolated Koin graphs, resources and navigation.
4. Native integrations: permission denial, stale actions, tile callbacks, route lifecycle and public API version checks.
5. Refinement: named screenshots, comparisons, responsive semantics, release inspection, full regression and frame samples. Human spoken TalkBack/full-period review remain explicitly pending unless observed.

## State inventory

Every row maps the approved state to the current implementation. `Fixture` means static debug-only
rendering and named native capture, never runtime audio evidence. Native ongoing notifications and
permission prompts remain withheld while their production backend is unavailable. No state was
silently replaced with a simulated runtime success.

| State ID | Owner | Implementation / preview / verification |
| --- | --- | --- |
| `home_active` | home | Fixture: named preview and [gallery render](preview-gallery/renders/HomeActive/home_active.webp); domain/Compose mapping checks |
| `home_off` | home | Fixture: named preview and [gallery render](preview-gallery/renders/HomeOff/home_off.webp); domain/Compose mapping checks |
| `home_starting` | home | Fixture: named preview and [gallery render](preview-gallery/renders/HomeStarting/home_starting.webp); domain/Compose mapping checks |
| `home_waiting` | home | Fixture: named preview and [gallery render](preview-gallery/renders/HomeWaiting/home_waiting.webp); domain/Compose mapping checks |
| `home_blocked` | home | Fixture: named preview and [gallery render](preview-gallery/renders/HomeBlocked/home_blocked.webp); domain/Compose mapping checks |
| `home_interrupted` | home | Fixture: named preview and [gallery render](preview-gallery/renders/HomeInterrupted/home_interrupted.webp); domain/Compose mapping checks |
| `home_route_bt_speaker` | home | Fixture: named preview and [gallery render](preview-gallery/renders/HomeRouteBtSpeaker/home_route_bt_speaker.webp); domain/Compose mapping checks |
| `home_route_unknown` | home | Fixture: named preview and [gallery render](preview-gallery/renders/HomeRouteUnknown/home_route_unknown.webp); domain/Compose mapping checks |
| `home_route_multiple` | home | Fixture: named preview and [gallery render](preview-gallery/renders/HomeRouteMultiple/home_route_multiple.webp); domain/Compose mapping checks |
| `depth_0` | depth | Fixture: named preview and [gallery render](preview-gallery/renders/Depth0/depth_0.webp); domain/Compose mapping checks |
| `depth_25` | depth | Fixture: named preview and [gallery render](preview-gallery/renders/Depth25/depth_25.webp); domain/Compose mapping checks |
| `depth_65` | depth | Fixture: named preview and [gallery render](preview-gallery/renders/Depth65/depth_65.webp); domain/Compose mapping checks |
| `depth_100` | depth | Fixture: named preview and [gallery render](preview-gallery/renders/Depth100/depth_100.webp); domain/Compose mapping checks |
| `depth_dormant` | depth | Fixture: named preview and [gallery render](preview-gallery/renders/DepthDormant/depth_dormant.webp); domain/Compose mapping checks |
| `depth_fixed` | depth | Fixture: named preview and [gallery render](preview-gallery/renders/DepthFixed/depth_fixed.webp); domain/Compose mapping checks |
| `route_speaker` | route | Fixture: named preview and [gallery render](preview-gallery/renders/RouteSpeaker/route_speaker.webp); domain/Compose mapping checks |
| `route_headphones` | route | Fixture: named preview and [gallery render](preview-gallery/renders/RouteHeadphones/route_headphones.webp); domain/Compose mapping checks |
| `route_earbuds` | route | Fixture: named preview and [gallery render](preview-gallery/renders/RouteEarbuds/route_earbuds.webp); domain/Compose mapping checks |
| `route_bt_speaker` | route | Fixture: named preview and [gallery render](preview-gallery/renders/RouteBtSpeaker/route_bt_speaker.webp); domain/Compose mapping checks |
| `route_wired` | route | Fixture: named preview and [gallery render](preview-gallery/renders/RouteWired/route_wired.webp); domain/Compose mapping checks |
| `route_usb` | route | Fixture: named preview and [gallery render](preview-gallery/renders/RouteUsb/route_usb.webp); domain/Compose mapping checks |
| `route_bt_generic` | route | Fixture: named preview and [gallery render](preview-gallery/renders/RouteBtGeneric/route_bt_generic.webp); domain/Compose mapping checks |
| `route_long` | route | Fixture: named preview and [gallery render](preview-gallery/renders/RouteLong/route_long.webp); domain/Compose mapping checks |
| `route_unknown` | route | Fixture: named preview and [gallery render](preview-gallery/renders/RouteUnknown/route_unknown.webp); domain/Compose mapping checks |
| `route_multiple` | route | Fixture: named preview and [gallery render](preview-gallery/renders/RouteMultiple/route_multiple.webp); domain/Compose mapping checks |
| `route_other` | route | Fixture: named preview and [gallery render](preview-gallery/renders/RouteOther/route_other.webp); domain/Compose mapping checks |
| `onboard_welcome` | onboard | Onboarding destination; named preview and [native capture](application-review/onboard_welcome.png); forward/Back/save tests |
| `onboard_compatibility` | onboard | Onboarding destination; named preview and [native capture](application-review/onboard_compatibility.png); forward/Back/save tests |
| `onboard_permissions` | onboard | Onboarding destination; named preview and [native capture](application-review/onboard_permissions.png); forward/Back/save tests |
| `onboard_permission_prompt` | onboard | Native permission variant withheld: no current live-notification feature needs permission; explanation/continuation implemented; no artificial OS prompt or grant |
| `onboard_permission_denied` | onboard | Native permission variant withheld: no current live-notification feature needs permission; explanation/continuation implemented; no artificial OS prompt or grant |
| `onboard_permission_granted` | onboard | Native permission variant withheld: no current live-notification feature needs permission; explanation/continuation implemented; no artificial OS prompt or grant |
| `onboard_permission_legacy` | onboard | Native permission variant withheld: no current live-notification feature needs permission; explanation/continuation implemented; no artificial OS prompt or grant |
| `onboard_ready` | onboard | Onboarding destination; named preview and [native capture](application-review/onboard_ready.png); forward/Back/save tests |
| `settings_default` | settings | Dedicated destination; named preview and [native capture](application-review/settings_default.png); application flow test |
| `settings_preferences_off` | settings | Named preview and native capture in application-review; confirmed-value preference tests; automation visibly unavailable in all runtime settings states |
| `settings_limited` | settings | Named preview and native capture in application-review; confirmed-value preference tests; automation visibly unavailable in all runtime settings states |
| `settings_notifications` | settings | Dedicated destination; named preview and [native capture](application-review/settings_notifications.png); application flow test |
| `settings_tile` | settings | Dedicated destination; named preview and [native capture](application-review/settings_tile.png); application flow test |
| `compat_overview` | compat | Dedicated destination; named preview and [native capture](application-review/compat_overview.png); application flow test |
| `compat_verified` | compat | Suppressed by current production restriction: no established eligible external session; no unverified app list |
| `compat_unknown` | compat | Compatibility maps shared availability/expected output; unknown/unavailable truthfulness tested; no separate app-eligibility claim |
| `compat_unsupported` | compat | Compatibility maps shared availability/expected output; unknown/unavailable truthfulness tested; no separate app-eligibility claim |
| `status_active` | status | Fixture: named preview and [gallery render](preview-gallery/renders/StatusActive/status_active.webp); domain/Compose mapping checks |
| `status_off` | status | Fixture: named preview and [gallery render](preview-gallery/renders/StatusOff/status_off.webp); domain/Compose mapping checks |
| `status_starting` | status | Fixture: named preview and [gallery render](preview-gallery/renders/StatusStarting/status_starting.webp); domain/Compose mapping checks |
| `status_waiting` | status | Fixture: named preview and [gallery render](preview-gallery/renders/StatusWaiting/status_waiting.webp); domain/Compose mapping checks |
| `status_blocked` | status | Fixture: named preview and [gallery render](preview-gallery/renders/StatusBlocked/status_blocked.webp); domain/Compose mapping checks |
| `status_interrupted` | status | Fixture: named preview and [gallery render](preview-gallery/renders/StatusInterrupted/status_interrupted.webp); domain/Compose mapping checks |
| `notification_active` | notification | Native builder/action boundary implemented; live posting backend-gated; no fabricated System UI capture. Denial is reconciled in notification settings |
| `notification_waiting` | notification | Native builder/action boundary implemented; live posting backend-gated; no fabricated System UI capture. Denial is reconciled in notification settings |
| `notification_blocked` | notification | Native builder/action boundary implemented; live posting backend-gated; no fabricated System UI capture. Denial is reconciled in notification settings |
| `notification_interrupted` | notification | Native builder/action boundary implemented; live posting backend-gated; no fabricated System UI capture. Denial is reconciled in notification settings |
| `notification_starting` | notification | Native builder/action boundary implemented; live posting backend-gated; no fabricated System UI capture. Denial is reconciled in notification settings |
| `notification_off` | notification | Native builder/action boundary implemented; live posting backend-gated; no fabricated System UI capture. Denial is reconciled in notification settings |
| `notification_denied` | notification | Native builder/action boundary implemented; live posting backend-gated; no fabricated System UI capture. Denial is reconciled in notification settings |
| `tile_active` | tile | Native TileService/evidence mapper and mapper tests; actual add/bind/long press verified; [Unavailable capture](application-review/native/tile_blocked.png). Active/waiting states remain backend-gated |
| `tile_off` | tile | Native TileService/evidence mapper and mapper tests; actual add/bind/long press verified; [Unavailable capture](application-review/native/tile_blocked.png). Active/waiting states remain backend-gated |
| `tile_waiting` | tile | Native TileService/evidence mapper and mapper tests; actual add/bind/long press verified; [Unavailable capture](application-review/native/tile_blocked.png). Active/waiting states remain backend-gated |
| `tile_blocked` | tile | Native TileService/evidence mapper and mapper tests; actual add/bind/long press verified; [Unavailable capture](application-review/native/tile_blocked.png). Active/waiting states remain backend-gated |
| `about` | about | Dedicated destination; named preview and [native capture](application-review/about.png); application flow test |
| `home_menu` | menu | Home overflow; [native capture](application-review/home_menu.png); application flow test |
