# Visual state atlas

The atlas contains original design references, including illustrative Android surfaces and
simulated processing states. Full-screen references use a 390 × 844 logical viewport at 3×.
For the current app UI, use the [Compose screen gallery](../app/src/debug/java/com/developersbreach/bassnoir/preview/AppPreviewGallery.kt).

## Home

| State ID                | Meaning                       | PNG                                                      |
|-------------------------|-------------------------------|----------------------------------------------------------|
| `home_active`           | Awakened                      | [View](../design/screens/home/home_active.png)           |
| `home_off`              | Dormant                       | [View](../design/screens/home/home_off.png)              |
| `home_starting`         | Awakening                     | [View](../design/screens/home/home_starting.png)         |
| `home_waiting`          | Waiting                       | [View](../design/screens/home/home_waiting.png)          |
| `home_blocked`          | Unavailable                   | [View](../design/screens/home/home_blocked.png)          |
| `home_interrupted`      | Interrupted                   | [View](../design/screens/home/home_interrupted.png)      |
| `home_route_bt_speaker` | Home / JBL Flip 6             | [View](../design/screens/home/home_route_bt_speaker.png) |
| `home_route_unknown`    | Home / Output unknown         | [View](../design/screens/home/home_route_unknown.png)    |
| `home_route_multiple`   | Home / Multiple audio outputs | [View](../design/screens/home/home_route_multiple.png)   |

## Depth

| State ID        | Meaning                | PNG                                                  |
|-----------------|------------------------|------------------------------------------------------|
| `depth_0`       | Depth / 0%             | [View](../design/components/depth/depth_0.png)       |
| `depth_25`      | Depth / 25%            | [View](../design/components/depth/depth_25.png)      |
| `depth_65`      | Depth / 65%            | [View](../design/components/depth/depth_65.png)      |
| `depth_100`     | Depth / 100%           | [View](../design/components/depth/depth_100.png)     |
| `depth_dormant` | Depth / dormant        | [View](../design/components/depth/depth_dormant.png) |
| `depth_fixed`   | Depth / fixed strength | [View](../design/components/depth/depth_fixed.png)   |

## Route

| State ID           | Meaning                                          | PNG                                                     |
|--------------------|--------------------------------------------------|---------------------------------------------------------|
| `route_speaker`    | Signal Path / Phone speaker                      | [View](../design/components/route/route_speaker.png)    |
| `route_headphones` | Signal Path / Sony WH-1000XM5                    | [View](../design/components/route/route_headphones.png) |
| `route_earbuds`    | Signal Path / Galaxy Buds3 Pro                   | [View](../design/components/route/route_earbuds.png)    |
| `route_bt_speaker` | Signal Path / JBL Flip 6                         | [View](../design/components/route/route_bt_speaker.png) |
| `route_wired`      | Signal Path / Wired headphones                   | [View](../design/components/route/route_wired.png)      |
| `route_usb`        | Signal Path / USB audio device                   | [View](../design/components/route/route_usb.png)        |
| `route_bt_generic` | Signal Path / Bluetooth audio                    | [View](../design/components/route/route_bt_generic.png) |
| `route_long`       | Signal Path / Bose QuietComfort Ultra Headphones | [View](../design/components/route/route_long.png)       |
| `route_unknown`    | Signal Path / Output unknown                     | [View](../design/components/route/route_unknown.png)    |
| `route_multiple`   | Signal Path / Multiple audio outputs             | [View](../design/components/route/route_multiple.png)   |
| `route_other`      | Signal Path / External audio                     | [View](../design/components/route/route_other.png)      |

## Onboard

| State ID                     | Meaning                                | PNG                                                              |
|------------------------------|----------------------------------------|------------------------------------------------------------------|
| `onboard_welcome`            | Welcome                                | [View](../design/screens/onboard/onboard_welcome.png)            |
| `onboard_compatibility`      | Compatibility expectations             | [View](../design/screens/onboard/onboard_compatibility.png)      |
| `onboard_permissions`        | Permissions / explanation              | [View](../design/screens/onboard/onboard_permissions.png)        |
| `onboard_permission_prompt`  | Notification permission / OS prompt    | [View](../design/screens/onboard/onboard_permission_prompt.png)  |
| `onboard_permission_denied`  | Notification permission / denied       | [View](../design/screens/onboard/onboard_permission_denied.png)  |
| `onboard_permission_granted` | Notification permission / granted      | [View](../design/screens/onboard/onboard_permission_granted.png) |
| `onboard_permission_legacy`  | Notification permission / not required | [View](../design/screens/onboard/onboard_permission_legacy.png)  |
| `onboard_ready`              | Ready to start                         | [View](../design/screens/onboard/onboard_ready.png)              |

## Settings

| State ID                   | Meaning                            | PNG                                                             |
|----------------------------|------------------------------------|-----------------------------------------------------------------|
| `settings_default`         | Settings / default                 | [View](../design/screens/settings/settings_default.png)         |
| `settings_preferences_off` | Settings / preferences off         | [View](../design/screens/settings/settings_preferences_off.png) |
| `settings_limited`         | Settings / restricted capabilities | [View](../design/screens/settings/settings_limited.png)         |
| `settings_notifications`   | Notification preferences           | [View](../design/screens/settings/settings_notifications.png)   |
| `settings_tile`            | Quick Settings setup               | [View](../design/screens/settings/settings_tile.png)            |

## Compat

| State ID             | Meaning                          | PNG                                                     |
|----------------------|----------------------------------|---------------------------------------------------------|
| `compat_overview`    | Audio compatibility              | [View](../design/screens/compat/compat_overview.png)    |
| `compat_verified`    | Compatibility / effect available | [View](../design/screens/compat/compat_verified.png)    |
| `compat_unknown`     | Compatibility / not yet verified | [View](../design/screens/compat/compat_unknown.png)     |
| `compat_unsupported` | Compatibility / unavailable      | [View](../design/screens/compat/compat_unsupported.png) |

## Status

| State ID             | Meaning                      | PNG                                                     |
|----------------------|------------------------------|---------------------------------------------------------|
| `status_active`      | Service status / Active      | [View](../design/screens/status/status_active.png)      |
| `status_off`         | Service status / Off         | [View](../design/screens/status/status_off.png)         |
| `status_starting`    | Service status / Starting    | [View](../design/screens/status/status_starting.png)    |
| `status_waiting`     | Service status / Waiting     | [View](../design/screens/status/status_waiting.png)     |
| `status_blocked`     | Service status / Unavailable | [View](../design/screens/status/status_blocked.png)     |
| `status_interrupted` | Service status / Interrupted | [View](../design/screens/status/status_interrupted.png) |

## Notification

| State ID                   | Meaning                          | PNG                                                                 |
|----------------------------|----------------------------------|---------------------------------------------------------------------|
| `notification_active`      | Notification / Active            | [View](../design/screens/notification/notification_active.png)      |
| `notification_waiting`     | Notification / Waiting           | [View](../design/screens/notification/notification_waiting.png)     |
| `notification_blocked`     | Notification / Unavailable       | [View](../design/screens/notification/notification_blocked.png)     |
| `notification_interrupted` | Notification / Interrupted       | [View](../design/screens/notification/notification_interrupted.png) |
| `notification_starting`    | Notification / Starting          | [View](../design/screens/notification/notification_starting.png)    |
| `notification_off`         | Notification / Off               | [View](../design/screens/notification/notification_off.png)         |
| `notification_denied`      | Notification / permission denied | [View](../design/screens/notification/notification_denied.png)      |

## Tile

| State ID       | Meaning                           | PNG                                             |
|----------------|-----------------------------------|-------------------------------------------------|
| `tile_active`  | Quick Settings tile / Active      | [View](../design/screens/tile/tile_active.png)  |
| `tile_off`     | Quick Settings tile / Off         | [View](../design/screens/tile/tile_off.png)     |
| `tile_waiting` | Quick Settings tile / Waiting     | [View](../design/screens/tile/tile_waiting.png) |
| `tile_blocked` | Quick Settings tile / Unavailable | [View](../design/screens/tile/tile_blocked.png) |

## About

| State ID | Meaning         | PNG                                       |
|----------|-----------------|-------------------------------------------|
| `about`  | About Bass Noir | [View](../design/screens/about/about.png) |

## Menu

| State ID    | Meaning              | PNG                                          |
|-------------|----------------------|----------------------------------------------|
| `home_menu` | Home / overflow menu | [View](../design/screens/menu/home_menu.png) |

