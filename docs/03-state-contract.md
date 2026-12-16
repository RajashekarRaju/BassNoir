# Playback and preference state

[PlaybackState](../core/audio/src/main/java/com/developersbreach/bassnoir/production/domain/PlaybackState.kt)
is the source of truth. A single
process-owned [PlaybackStore](../core/audio/src/main/java/com/developersbreach/bassnoir/production/domain/PlaybackStore.kt)
serializes requests and backend observations. Home, Service status, and native entry points derive
from the same state.

Milestone acceptance and outstanding lifecycle work are tracked in [TASKS.md](TASKS.md).

| State axis          | Meaning                                                                        |
|---------------------|--------------------------------------------------------------------------------|
| Playback request    | The user's Dormant or Awakened request                                         |
| Processing evidence | Availability, attachment, native control, native enablement, and typed failure |
| Depth               | Requested value, optional backend-applied value, and adjustment capability     |
| Expected route      | Android-reported output, multiple outputs, or unknown                          |
| Preferences         | Initialization and persistence outcomes, independent of native processing      |
| Recovery            | Whether the request can be changed and whether cleanup is pending or failed    |

## Status and recovery

- **Dormant** follows startup with no live request or confirmed cleanup.
- **Awakening** and **Waiting** are transitional states supported by backend evidence.
- **Awakened** requires an available backend, confirmed attachment, native control, and native
  enablement. Screenshots of this state may use debug fixtures.
- **Unavailable** reflects an unsupported or unavailable processing request. The production backend
  currently reports unavailable.
- **Turning off** indicates a Dormant request with cleanup still unconfirmed. **Interrupted** covers
  consequential native failure, including failed cleanup. The store blocks another attachment while
  cleanup remains unresolved.

Backend reports carry a generation so stale results cannot revive a canceled request. The store owns
recovery eligibility. A route update changes expected output and supplies no proof of attachment or
processing. Notification access is independent of playback status.

## Persistence

Preferred Depth defaults to 65 and can be edited while Dormant. The two preference repository views
share one Preferences DataStore. Onboarding completion and supported display and memory settings are
persisted. Remembered requests are inert preferences. The process starts Dormant and never restores
native handles, session authorization, or an active effect.

A failed preference read can block edits. A failed write preserves the current in-memory value and
exposes a typed error. Corrupt data is preserved for recovery. See
the [DataStore](blueprints/DataStore-Blueprint.md)
and [error handling](blueprints/Error-Handling-Blueprint.md) blueprints.

## Phone-only session runtime (debug; release blocked by native orphan retention)

The approved production direction trusts the documented player announcement protocol instead of
independent ADB ownership, route and chain inventory checks. These are player claims, not proof of
native ownership. No package allowlist, Session 0 processing or priority-based control reclaim exists.
`SessionPlaybackBackend` feeds the existing PlaybackStore. `PlayerSessionLease` rejects nonpositive,
malformed, conflicting and multiple session claims; a close/reopen invalidates the armed revision.
Public playback count is a conservative ambiguity check, not an application identity lookup.

An explicit Home gesture requests real output-meter access if missing. Android names that permission
microphone access; the runtime only creates Visualizer on the output mix, never microphone input.
False permission callbacks never label denial or activate; refreshed Android permission state is
required. Returning from permission settings changes the notice, not the request. No remembered
preference or permission grant on its own activates processing.

A visible explicit request starts a nonsticky special-use foreground service. Its generation must
match the store before it confirms execution; native construction waits for that confirmation.
The service retains expected-route observation while Home is backgrounded. Required execution
notification and optional live-status delivery are separate channels and lifetimes. An old execution
notification action uses an immutable generation-specific PendingIntent and process token; it cannot
cancel a newer request. Service destruction or task removal cancels the current request synchronously. `stopWithTask=false`
allows `onTaskRemoved` to perform native cleanup before stopping itself; automatic stop-with-task
was observed to kill the process before cleanup and must not be reintroduced.

Waiting remains cancellable while awaiting one cooperating player's OPEN after a request. Starting
music later can satisfy that same explicit request; no silent timeout leaves a false waiting state. New OPEN cannot restart a run stopped for loss of control, headroom, route or
native error. A new user request is required. Depth starts at neutral 0 and only rises on a fresh
mix peak below -3 dBFS. Missing readings expire after 750 ms. Native readback, stage and limiter
validation, route/session invalidation, permission revocation and execution loss stop processing.
A neutral attached effect waiting for headroom reports typed HeadroomUnavailable and Waiting,
not Awakened; confirmed positive Depth clears that waiting reason. Dormant can cancel throughout.
The shared Reference engine preserves the prior DSP configuration and restoration sequence.

A private journal contains the active session number and claimed package, never activation authority.
Normal Dormant requires native restoration/release and meter release. Uncertain cleanup stays blocked.
Debug native operations are serialized with best-effort fatal Java/Kotlin exception cleanup. The
handler prevents later native writes and delegates to Android even if cleanup fails or the lock is
unavailable. It creates no recovery authority and cannot intercept SIGKILL/native process death.
After process death startup remains off and reports the uncertainty. On the Pixel 6a a hard process
kill retained enabled native DynamicsProcessing with zero clients until the player session ended.
This is a production release blocker: off at startup describes the app's request, not guaranteed
cessation of an orphaned external native effect. No autonomous reclaim is permitted. Under the approved cooperating-
player contract, only a different positive session announced by the same claimed player, with a single
playing lease, can retire the prior session. Merely pausing/resuming the same numeric session or
restarting Bass Noir cannot clear it. This retires a protocol lease; it does not claim that the old
native configuration was restored or that the global inventory is empty. Restart the player if needed.

Release still uses UnavailablePlaybackBackend because abrupt process death retained enabled orphaned native processing. The completed permission/recovery flow does not resolve that native lifecycle issue.
The runtime, Reference engine, service and native audio permissions are confined to debug sources.
The release variant has no execution host/service and its Activity visibility boundary is inert.
The special-use service declaration describes effect control, not media playback or microphone
recording. Store publication claims only what the current adapter verifies; Play policy approval
is a separate distribution review, not a result established by local tests.

## Historical supervised debug lane

## Supervised debug playback through Home

The subsequently approved public-session experiment now supplies a transient player
claim verifier to debug Home. It does not assert independent native ownership or global
chain absence. Attachment requires exactly one positive, fresh announced session and
one public playback configuration; close/reopen revisions invalidate a run even when
the numeric session is reused. Native restoration must still be known: a persisted
uncertainty marker cannot be cleared using an unattempted adapter in a new process.
This foreground experiment has not been promoted to release.

A phone-only adapter cannot inherit the supervised lane's independently verified
ownership/route/inventory guarantees merely by replacing host replies with player
broadcast extras. Treat those extras as claims; document and resolve the production
trust contract before enabling attachment. A positive session announcement is discovery
evidence, not native ownership or proof that no competing effect exists.

The debug variant supplies `SupervisedPlaybackBackend` to the same process PlaybackStore. Release continues
using `UnavailablePlaybackBackend`. The backend name describes its generic command, monitoring and
cleanup responsibilities. The host currently verifies Spotify only; a generic backend name supplies
no evidence of other players' compatibility. Keep player identity/provenance checks in their owning
verification path. No feature renderer, preference contract, notification or tile
owns a second processing state. Debug startup remains Dormant. Authorization and native handles
are never restored. A private cleanup uncertainty marker prevents process restart from erasing a
failed or interrupted cleanup outcome; it contains no authorization.

With the host supervisor armed, each foreground Home Awaken request creates a new random challenge.
The host verifies the live Spotify UID, native track/port/session, actual output thread route,
independent policy route and empty native effect inventory. The reply is consumed once within
the two-second challenge deadline; construction follows without a coroutine suspension. This is
operator evidence with the accepted residual construction race, not player consent or a production
ownership guarantee. No announcement is fabricated. No automatic reclaim or Session 0 effect
attachment is permitted. Session 0 is used only by the output-mix peak monitor.

Attachment starts at native Depth 0. The unchanged REFERENCE profile receives preferred Depth only
with a fresh output-mix peak below −3 dBFS. Measurements are scoped to the run and Depth revision;
the 750 ms monitor timeout, threshold crossing and native control/enable loss stop the run.
The host rechecks track/session, playback, route and the two owned native chains during the
run. Missing host verification stops within a two-second challenge plus the 400 ms poll interval.
Backgrounding the main activity clears its expected route and stops attachment. This lane has no
processing foreground service and requires the application to remain visible.

Dormant disables/restores/releases synchronously, then waits for independent host confirmation that
the native chains are absent. Only restored native settings, released meter and an empty inventory
permit confirmed Dormancy and another attachment. A stopped host can reconnect to complete pending
chain verification while the same process retains verified restoration. Unknown restoration or a
crash remains blocked for operator investigation. Each subsequent Awaken performs a new preflight;
no previous reply authorizes reattachment. A changed native track/session requires a new supervisor.

Media volume is not an authorization condition. The supervisor has no exact index, ceiling, mute
restriction or dependency on consistent volume diagnostics. Zero, mute and volume changes across
the device's full range do not invalidate an otherwise verified session. Native mix headroom
monitoring remains independent and can stop processing regardless of listening volume; no volume
change alters DSP configuration or bypasses fresh session, route, effect-chain or cleanup checks.

## Onboarding capability disclosure

Optional Android notification access is implemented independently of audio backend availability.
Permissions refreshes Android grant, rationale, policy, app blocking and the existing status channel
and channel-group state on resume and after a native permission result. API 31–32 query actual
notification settings and never request a runtime permission. API 33+ request POST_NOTIFICATIONS
only on an explicit Allow action. Continue/Not now always remain available without access.

The shared DataStore stores request history before launching the native dialog, and records a
confirmed denial when Android reports rationale eligibility. A false permission callback alone is
not a denial. Rationale=false requires observed denial history (or policy/channel blocking) before
routing to system settings. Unconfirmed results remain Dismissed, with an explicit retry option.
Android remains authoritative for grants; no grant is persisted. Storage or platform-launch failures
surface localized messages and never prevent skipping notifications. No automatic prompt/retry occurs.

OnboardingEffect is destination-owned pending state, acknowledged immediately before its UI host
launches a request/settings/navigation action. ActivityResultRegistry restores in-flight native
requests through activity recreation. A consumed effect is never replayed; a new process only reads
history and Android state. Completion still atomically persists CompleteOnboarding, replaces the
stack with Home and never authorizes or activates audio. Both builds can publish an optional native
status notification after completion; production audio remains unavailable. Permission grants do
not authorize attachment, activate processing or alter its lifetime.


## Native status delivery

App composes one StatusNotificationCoordinator from the existing PlaybackStore.state, the shared
AppPreferencesRepository, a process Main scope and the Android notification sink. It starts
idempotently from MainActivity, clears an earlier process's status, waits for restored preferences
and completed onboarding, and observes confirmed state. The feature-owned NotificationsDelivery
port exposes presentation state and explicit refresh to Settings; it contains no audio authority.

The native title uses the same PlaybackStatus as Home and optional selected Depth (not an assertion
of applied DSP depth). Status, generation and action changes publish immediately; slider-only
changes coalesce for 250 ms. Android owns the low-importance, silent, dismissible presentation.
The only actions are Details and Disable request. Disable validates a process nonce, then dispatches
CancelRequest(generation); the reducer checks current generation and CanCancel again. Old process
or generation actions cannot activate or cancel a newer request. Releasing and failed cleanup
remain visible as such; notification success never substitutes for native cleanup evidence.

Dismissal suppresses that generation, including Depth refreshes and lease renewal. A new request
generation can show status again. A 30-second expiry is renewed every 10 seconds while published;
an unrenewed notification expires rather than presenting an active claim indefinitely after process
death. Android scheduling may delay renewal: this is ordinary optional status, not a foreground
service or an audio execution guarantee. Cold startup remains Dormant (or reports uncertain cleanup)
and never restores authorization. App/channel/group blocking, resume and locale changes reconcile
native availability. Access, preference, publish and cancel failures remain separate from audio.
A failed cancellation is reported, and expiry bounds stale presentation if the OS accepts it.


### Debug monitor eligibility after reinstall

The armed host supervisor prepares the real output-mix meter permission on every attachment
preflight, not only at startup. Runtime grants are install-scoped and are never assumed to survive
reinstall. Native debug code checks RECORD_AUDIO after the host response and before effect
construction without suspending between verification and attachment. Missing access rejects the
request as unavailable without creating an effect. If the monitor constructor still fails despite
permission, existing stop, restoration and cleanup rules apply. Active and cleanup verification
never grant access. This creates no production permission request, persistence or audio capability.


### Explicit cleanup verification

Interrupted can mean a Dormant request with ReleaseFailed, not an active request the user can
switch off. For backends advertising supportsCleanupVerification, Home exposes its existing hero
as a localized Recheck cleanup button in that state. HomeViewModel maps the action to VerifyCleanup;
the audio store requires a Dormant request, CleanupFailed and no check already pending. It marks
attachment Checking and invokes the backend's generation-scoped, read-only verification method.
The request, generation, selected Depth, remembered request and attachment authority never change.
Only complete current-generation detached/disabled evidence clears the failure and shows Dormant.
Duplicate checks, unsupported backends and checking while Awakened are rejected. Failure retains
Interrupted and the explanation; it never fabricates successful shutdown or starts processing.

The supervised debug backend reruns its existing disable/release and host empty-inventory checks.
A cleanup response may identify session zero when the new process has never armed a target: this
is read-only global inventory verification, not construction on session zero. Preflight and active
responses still require a positive session. A new supervisor need not first attach to verify cleanup.
No attachment retry or automatic control reclaim is introduced. Release does not advertise this
experimental recovery capability.
