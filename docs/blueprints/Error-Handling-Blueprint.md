# Error handling blueprint

Status: Reviewed for Phase 1.2.1. See the phase record for verification and open work.

## Phase 1.2.1 policy boundary

The existing reducer and generation checks carry over. The store still accepts Retry for an
on request. Production exposes no Retry action because its evidence model cannot authorize
a safe restart. Home rejects an attempted restart while an off request has uncertain or failed
cleanup. Service status only dispatches Disable if the authoritative request is still on.
These are presentation safeguards. Future adapter eligibility and reducer policy require
their own review.

Home keeps Turning off and Interrupted visible, includes failure detail in accessibility
semantics, and shows an inline warning when the headline does not express the failure.
Service status renders availability and fault independently, including separate requested and
last reported applied Depth on write failure. Shared copy lives in `core:ui`.

## Use When

Any operation can fail, be unsupported, be cancelled, return partial data, lose authority, or leave
its outcome uncertain. Include startup, storage, permission, platform integration, navigation, audio
and cleanup. Error design is part of the feature contract before implementation.

## Good Existing Examples

`PlaybackFailure` in Phase 1.1, Phase 1.2 `releaseRequested`, `PlaybackStatus.Releasing` and the
precedence of `ReleaseFailed -> Interrupted` are evidence-based starting points. Phase 0.7 ownership
tests demonstrate why failed construction and uncertain cleanup cannot be treated as ordinary
retryable errors. No runtime production audio attachment is approved.

## Expected Files And Module Placement

Owning domain module defines typed failures (`core/audio/PlaybackFailure`, later preference failure
types). Platform/repository adapters translate expected exceptions at boundary and record sanitized
diagnostics. Feature `mapper/*ErrorMapper.kt` maps to feature-owned localized copy, severity, and
allowed recovery presentation. `core/ui` can define a narrow common presentation contract, and
`core/designsystem` owns accessible presentation components. Avoid a universal `AppError` with
dozens of unrelated values; share only genuinely common abstractions.

## Ownership Boundaries

- Domain determines actual failure and recovery safety. UI never interprets raw exceptions or
  decides whether audio is safe to retry.
- Expected unavailability, denied permission, cancellation and empty data are distinct from
  operational faults. Treat uncertainty as a distinct safety-relevant result.
- Preserve last confirmed evidence and operation identity; do not claim a new successful observation
  when an operation failed.
- Technical details and user-facing copy are separate. No identifiers, audio content, raw paths or
  stack traces in user notices; no sensitive material in routine logs. Retain existing private
  research evidence procedures separately.

## State/Data Flow

Adapter returns typed failure or success to owner; owner updates state, feature mapper creates
persistent notice, pure screen renders it. User action returns a typed event; owner revalidates
recovery and serializes it. Log failure once at the owning boundary; do not repeat on every render.
Avoid generic exception swallowing or `runCatching` around suspending work unless cancellation is
explicitly rethrown.

| Condition                              | User-facing meaning                       | Recovery policy                                                                                             |
|----------------------------------------|-------------------------------------------|-------------------------------------------------------------------------------------------------------------|
| Runtime backend unavailable            | Enhancement is unavailable                | Details; do not imply running or auto retry                                                                 |
| Unsupported capability                 | Not supported in this context             | Explain limitation; no retry unless capability changes                                                      |
| AttachFailed                           | Could not start enhancement               | Only explicitly authorized retry if prior cleanup and eligibility established; no production attachment now |
| ControlLost                            | Enhancement interrupted                   | Fail closed; no automatic reclaim                                                                           |
| ServiceFailed                          | Service interrupted                       | Recovery only when domain verifies safe conditions                                                          |
| DepthWriteFailed                       | Requested Depth may not have been applied | Preserve preferred value and show last confirmed actual value/unknown                                       |
| Release requested, no confirmation     | Turning off…                              | Await evidence; do not claim Dormant                                                                        |
| ReleaseFailed                          | Unable to confirm enhancement stopped     | Persistent Interrupted; do not offer blind restart or claim inactive                                        |
| Notification denied/cancelled (future) | Notifications not enabled                 | Continue; explain optional settings access                                                                  |
| Preference read/write failure (future) | Could not load/save preferences           | Safe defaults or retain previous value, disclose unsaved changes; retry only bounded/safe                   |

The recovery rows distinguish current presentation from future backend eligibility. The store
still accepts `Retry` while requested Awakened. Revisit that policy before exposing a retry action. Do not silently alter native behavior during
refactor. Existing diagnostics authorization is unchanged.

## Mapper Placement

Illustrative presentation contract; no domain dependency or Android Context in it:

```kotlin
sealed interface UiText {
    data class Resource(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText
    data class Literal(val value: String) : UiText // external data only, never authored copy
}
enum class NoticeSeverity { Info, Warning, Critical }
enum class RecoveryAction { Details, Retry, OpenSettings }
data class NoticeUiModel(
    val message: UiText,
    val severity: NoticeSeverity,
    val action: RecoveryAction? = null,
)
```

For each feature, map the domain failure exhaustively. Example:

```kotlin
fun mapHomeFailure(failure: PlaybackFailure?): NoticeUiModel? = when (failure) {
    null -> null
    PlaybackFailure.AttachFailed -> warning(R.string.home_error_attach)
    PlaybackFailure.ControlLost -> warning(R.string.home_error_control)
    PlaybackFailure.ServiceFailed -> warning(R.string.home_error_service)
    PlaybackFailure.DepthWriteFailed -> warning(R.string.home_error_depth)
    PlaybackFailure.ReleaseFailed -> NoticeUiModel(
        UiText.Resource(R.string.home_error_release), NoticeSeverity.Critical,
        RecoveryAction.Details,
    )
}
private fun warning(@StringRes id: Int) = NoticeUiModel(
    UiText.Resource(id), NoticeSeverity.Warning, RecoveryAction.Details,
)
```

`warning` and resource IDs are proposed. Notice mapping must combine with availability/status and
recovery policy rather than overwrite other evidence; do not generate duplicate notices for the same
incident. Service status can display more detail. A Home critical notice must remain accessible even
if decorative or route content is absent. Error actions dispatch feature events and are revalidated
by domain; no generic retry blindly invokes a native operation.

## DI Ownership

Inject technical collaborators and a narrow sanitized diagnostic logger if useful; app provides
implementation. UI receives a notice, not logger, exception, service or Context. No crash-reporting
SDK or network upload without separate approval. For future adapters, catch only expected platform
exceptions, map at the boundary, rethrow cancellation and preserve unexpected programming failures
through the established crash/test strategy. Never suppress failure in a `finally` cleanup path;
retain original and cleanup outcomes distinctly.

## Error Handling

Presentation policy: inline notice for ongoing recoverable failure, persistent visible status for
critical uncertainty, full-screen error only when no usable content remains, snackbar/toast only for
noncritical transient feedback. Dialog only when a genuine user choice is needed. Show what
happened, what is still known, and what the user can safely do. Use accessible text/icon and
contrast rather than color alone; live region for meaningful changes, not repeated identical
announcements. No raw technical jargon unless needed in separate diagnostics. No silent optimistic
success. For a failure after partial work, preserve partial outcome and do not retry automatically
without idempotency/cleanup evidence.

## Tests

For every operation: success, expected failure, unknown/unsupported, cancellation (if async),
duplicate requests, stale completions, recovery success/failure, and uncertain cleanup where
relevant. Assert user-visible copy/action eligibility, not only exception type. Test critical notice
survives navigation/recreation while underlying state persists; do not persist a claim of native
ownership across process death. Verify no retry on release failure or automatic reclaim; test
failure does not destroy preferred depth. Test logging redaction and no repeated events. Add preview
fixtures for each meaningful failure and screenshot/contrast checks.

## Verification

Review typed failure coverage and safe action matrix before coding; execute focused tests, UI error
branches, release build/lint and privacy review. Identify existing behavior that violates the
proposed contract; resolve through explicit approved safety change, not accidental refactor. Do not
resume Phase 0.7 experiments.

## Anti-Patterns

`catch (Throwable) {}`; exposing `exception.message`; boolean success flags that erase uncertainty;
universal retry button; optimistic Dormant; disposable snackbar as only critical failure signal;
logging private session or music data; treating cancellation as error; attaching as a fallback.

## Related Guards

Proposed cancellation/exception lint rules (where reliable), exhaustive mapper tests, error-state
previews, action-policy tests, release exclusion tests. See State, UI and Design System blueprints.
