# Error handling blueprint

Keep failures typed in their owning domain. Map to localized text in presentation,
keeping storage failure distinct from attachment availability and native failure. Home
and Service Status present storage errors independently of playback status. A failed
save leaves the current preferred Depth in memory. A corrupted backing file is kept for
a separately reviewed recovery policy.

```kotlin
enum class RequestRecovery { CanRequest, CanCancel, AwaitingCleanup, CleanupFailed }

// HomeStateMapper.kt
canToggle = requestRecovery == RequestRecovery.CanRequest ||
    requestRecovery == RequestRecovery.CanCancel
```

The store revalidates actions for every entry point. `SetRequest(Dormant)` is idempotent.
Turning off requires detached and disabled evidence from the current generation without
held native control. Unconfirmed cleanup blocks restart. Failed cleanup stays Interrupted
through incomplete reports. A complete current-generation cleanup observation can clear
it. Retry is a no-op while the backend lacks a proven recovery policy. Explicit cleanup verification
is a separate capability-gated domain intent: it cannot request enhancement, change generation or
write preferences. Home must expose its localized recovery action for a supported failed-cleanup
state, disable duplicate checks, and preserve Interrupted until native cleanup is confirmed. An unavailable
backend remains distinct from a failed cleanup.

```kotlin
fun PreferenceFailure.message() = UiText.Resource(when (this) {
    PreferenceFailure.Read -> R.string.preference_error_read
    PreferenceFailure.Write -> R.string.preference_error_write
    PreferenceFailure.Corruption -> R.string.preference_error_corruption
})
```

For DataStore, IO read and write failures are recoverable on a later read or explicit
edit. Corruption requires a reviewed recovery path. Preserve cancellation and unexpected
programming errors. Diagnostics report typed reason codes and existing guarded probe
telemetry stays debug-only. Resource-backed notices never expose an exception message,
stack trace, file contents, or device/session identifiers.

Tests cover lost control, stale observations, duplicate disable, blocked restart,
preference write failure, corruption and cancellation.

Native tile-add outcomes are typed Added/AlreadyAdded/NotAdded/Unavailable/Failed and remain in
QuickSettingsState. System settings launch failures remain in NotificationsState. Expected output
registration/query failures log typed permission/platform reasons and render Unknown. Native
notification actions validate a process token and generation before dispatching; the domain
revalidates the generation and cancel-only recovery restriction atomically. Notification delivery
reports typed access, preferences, publish and cancellation failures independently of audio. It
cancels stale content when possible and offers an explicit Settings retry. No processing FGS starts. Optional notification permission is independent of audio eligibility: native launch
and history persistence failures remain visible in OnboardingState, with a safe continue action. Onboarding corruption has a distinct explanation and no
unsafe reset/retry. A failed launch read offers safe reread without starting onboarding anew.

For Settings and Notifications, track read and write failures independently. A failed read blocks
edits. Reload preferences reconnects observation and clears retryable notices. A successful write
can clear its own failure while the current read failure remains visible. Home observes Depth
preference read failures after initial restoration and suspends persistence until valid storage is
read again. The native route observation adapter rolls back a partial callback registration and
retries unregistration when needed.
