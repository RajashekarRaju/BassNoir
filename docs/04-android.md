# Android implementation and feasibility

## Critical gate

The Android `BassBoost` effect is session-scoped. Global output mix (session 0) attachment is
deprecated; support for third-party playback is not guaranteed. Start with a device/API/OEM matrix
and prove supported session attachment/control before building a persistent production service. Do
not assume a global session workaround, use hidden APIs, scan Bluetooth, capture audio, or request
unrelated permissions. If universal operation is unavailable, ship only truthful supported
functionality or revise product scope. No engine code or device tests were performed for this
handoff.

### Kotlin architecture

`ui/theme` tokens; `ui/components` LivingSoundSurface, DepthControl, SignalPath, SettingRow;
`ui/screens` onboarding/home/settings/status/compat/about; `domain` immutable
state/reducer/commands; `data` DataStore preferences, Android route adapter, effect adapter;
`service` lifecycle owner if justified; `system` notification and TileService adapters; `testing`
fake engine/route/permission. One source of truth in service/repository, StateFlow collected
lifecycle-aware by Compose. A shared controller serializes operations across UI/tile/notification.
No Compose recomposition may allocate or attach effect handles. Release on stop/session
close/control loss as appropriate. Use secure explicit PendingIntents and receiver export rules,
validate session events and avoid trusting arbitrary broadcasts. Do not persist raw device
identifiers or collect data beyond feature need.

### Effect backend

- Query supported effect descriptors as a hint only; construct `BassBoost` for a valid authorized
  audio session, check control, `setEnabled` success and effective state; handle unsupported
  operation/runtime exceptions/control loss. Treat session announcements (`AudioEffect` open/close
  control session) as optional signals, not comprehensive discovery; verify sender/validity and
  actual platform delivery on target SDK. Do not promise access to other apps' sessions.
- Strength mapping: UI requested `0..100`, backend `0..1000` where supported (`percent * 10` as
  Short). `getStrengthSupported()` may be false; use fixed state, do not invoke unsupported changes;
  `getRoundedStrength()` if supported, not a measurement of sound. Actual rounding may differ. If
  strength write fails, retain requested value and report backend failure. Confirm enabled/control
  independently. Handle multiple sessions with individual resources and scoped status. No effect
  attachment while off.
- `MODIFY_AUDIO_SETTINGS` is normal manifest permission; no user runtime dialog for it. Do not fake
  an OS prompt. `POST_NOTIFICATIONS` is runtime permission on API 33+; request via activity only
  with context, show denied/skip state and settings link. Older versions don't use this runtime
  permission; channels may still be disabled. Foreground service notification requirement is
  distinct from notification permission; Android 13+ denied permission may leave service shown in
  task manager rather than drawer.

### Routing

API 33+:
`AudioManager.getAudioDevicesForAttributes(AudioAttributes.Builder().setUsage(USAGE_MEDIA).setContentType(CONTENT_TYPE_MUSIC).build())`
returns devices expected for those attributes, not proof of playback for other apps.
`AudioDeviceInfo.type` + `productName` when meaningful. Register `AudioDeviceCallback` to trigger
recomputation; connection changes alone are not all route changes, refresh on resume and relevant
supported callbacks. Earlier APIs: `getDevices(GET_DEVICES_OUTPUTS)` lists connected devices, not
actual selected media route. Unless a trustworthy public route source exists, show Unknown rather
than pretend first connected device is selected. No device selection/routing mutation. Handle
multiple routes explicitly. No Bluetooth scan/connect permission merely to populate this row; handle
missing names gracefully.

### Notification and Quick Settings

Use native notification channel and ongoing notification while a compliant foreground service
actually runs; immutable intents for Details/Disable, update content only on meaningful changes.
Android controls appearance, dismissal rules and channel visibility. No app option to suppress a
mandatory notification. If only transient operation, use no ongoing notification when off; do not
resurrect service from a disabled notification. For `TileService` use `STATE_ACTIVE` only for
confirmed active, `STATE_INACTIVE` for off/waiting/starting/interrupted, `STATE_UNAVAILABLE` for
truly unavailable/non-actionable. Labels/subtitles subject to API/OS. Click sends shared request or
launches activity if required; long press OS behavior. Request add-tile via
`StatusBarManager.requestAddTileService` API 33+ with fallback manual instructions. No fake system
UI in shipped app.

### Foreground/background and boot

Android 14+ requires appropriate declared FGS type and permission for relevant target.
`mediaPlayback` is not automatically justified for a utility that does not itself play media.
Evaluate actual architecture, Android policy and Play requirements before selecting type;
`specialUse` if genuinely eligible requires declaration/review, not a bypass. Android 12+ background
FGS starts restricted; later versions impose boot restrictions (e.g., Android 15+ mediaPlayback from
BOOT_COMPLETED for applicable target). No automatic start on playback or boot unless proven lawful
and reliably observable; gate/defer. No infinite restart or battery-exemption prompt by default.
Save desired preferences via DataStore; process restart revalidates instead of restoring Active.

## Official references (checked 25 Nov 2026)

- https://developer.android.com/reference/android/media/audiofx/BassBoost
- https://developer.android.com/reference/android/media/audiofx/AudioEffect
- https://developer.android.com/reference/android/media/AudioManager
- https://developer.android.com/reference/android/media/AudioDeviceInfo
- https://developer.android.com/develop/background-work/services/fgs/service-types
- https://developer.android.com/develop/background-work/services/fgs/declare
- https://developer.android.com/develop/ui/views/notifications/notification-permission
- https://developer.android.com/develop/ui/views/quicksettings-tiles

The first five effect/routing/FGS claims were checked against Android Developer search results;
additional links are implementation reading references, not a claim that every detail was
independently device-tested. Verify current target-specific behavior before release.
