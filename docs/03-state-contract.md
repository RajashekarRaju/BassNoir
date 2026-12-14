# Playback and preference state

[PlaybackState](../core/audio/src/main/java/com/developersbreach/bassnoir/production/domain/PlaybackState.kt)
is the source of truth. A single
process-owned [PlaybackStore](../core/audio/src/main/java/com/developersbreach/bassnoir/production/domain/PlaybackStore.kt)
serializes requests and backend observations. Home, Service status, and native entry points derive
from the same state.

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

## Supervised debug playback through Home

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
