# State contract

Single immutable `UiState` with independent axes. Do not make `isEnabled` the entire state. All
surfaces derive from the same store. Use one serialized command path; backend updates carry a
generation ID so late results cannot revive disabled effects. See reference Kotlin in
implementation.

| Axis            | Values                                                                                              |
|-----------------|-----------------------------------------------------------------------------------------------------|
| Desired request | Off / On                                                                                            |
| Effect result   | Off / Starting / Active / Waiting / Unavailable / Interrupted                                       |
| Depth           | requested integer 0..100; actual rounded strength nullable; capability Unknown / Adjustable / Fixed |
| Route           | Unknown / One(kind, meaningfulName?) / Multiple; confidence Expected / ConnectedOnly / Unknown      |
| Permission      | NotRequired / NotAsked / Granted / Denied; channel enabled independent                              |
| Service         | Stopped / Starting / Running / Failed; independent from effect result                               |
| Settings        | rememberDepth, rememberRequest, startOnPlayback (capability gated), showDepthInStatus               |

## Derived home states

| ID suffix   | Request | Effect                                       | Hero        | Notification / tile                                                         |
|-------------|---------|----------------------------------------------|-------------|-----------------------------------------------------------------------------|
| off         | Off     | no request yet or release confirmed           | Dormant     | Cancel ongoing when legal; inactive tile                                    |
| starting    | On      | Starting                                     | Awakening   | Starting / inactive or transitional                                         |
| active      | On      | confirmed enabled                            | Awakened    | Active / active tile                                                        |
| waiting     | On      | no eligible session confirmed                | Waiting     | Waiting / inactive, labeled                                                 |
| blocked     | On      | rejected or unsupported                      | Unavailable | Unavailable / unavailable if no valid action; otherwise inactive + recovery |
| interrupted | On/Off  | control lost, service failure or failed cleanup | Interrupted | Interrupted / inactive or unavailable                                       |

Active means effect successfully enabled on an eligible session while control is held, not proof of
acoustic gain or other apps' playback. For multiple eligible sessions active if at least one
verified; show scoped status and optional counts in details, never imply all. At Depth 0 request can
stay active; no positive strength requested. No confirmed route does not force Unavailable.
Bluetooth connection is not a condition for effect state. A route change may require backend
reevaluation, but does not change desired request or Depth. Unknown output is informational, not a
warning. Notification denied never overrides the effect state.

## Transitions / side effects

- Tap hero when Off → request On, increment generation, Starting; start only in legal context and
  probe. Success + control → Active; no confirmed session → Waiting; unsupported/error →
  Unavailable. No backend success → no Awakened.
- Tap any requested-on state → Off, increment generation, cancel pending work and release owned
  effects. While cleanup is unresolved, Home shows Turning off with the request unchecked. A
  current-generation report must confirm detached and disabled before Home presents Dormant.
  Failed cleanup shows Interrupted and the details screen explains the error. Reject stale
  callbacks from a prior generation. Cancel notification or stop service where appropriate.
- Session appears while Waiting → attempt attach if allowed → Starting → result. Session ends →
  release that session; if none eligible → Waiting. Loss of control → Interrupted if no other
  confirmed enabled session. Explicit retry → Starting, not a busy loop. Limit automatic
  retries/backoff.
- Route changes → recalculate expected route, update only route field; reevaluate effect only if
  backend requires it.
- Slider change → update desired percent immediately; coalesce backend writes; when requested On and
  adjustable, set strength and read back result. When Off, never attach effect merely because slider
  moves. Failed strength write does not silently claim success; surface in status details and keep
  preference.
- Permission result → update notification permission, no artificial effect failure. Channel disabled
  has separate state. Process death → rebuild from persistence, recheck permissions/route; no stale
  Active; if no legal foreground start, show Dormant or Waiting depending on request policy with
  explanation. Stop commands idempotent; notification and tile share same commands. No polling that
  claims playback detection when unavailable.

## Signal Path mapping

| Image suffix | Example                            | Rule                                                 |
|--------------|------------------------------------|------------------------------------------------------|
| speaker      | Phone speaker                      | Built-in speaker type                                |
| headphones   | Sony WH-1000XM5                    | Bluetooth headphone icon only if known subtype       |
| earbuds      | Galaxy Buds3 Pro                   | Earbud icon only with reliable subtype               |
| bt_speaker   | JBL Flip 6                         | Speaker icon only with reliable subtype              |
| wired        | Wired headphones                   | Wired headset/headphones type                        |
| usb          | USB audio device                   | USB device/headset/accessory                         |
| bt_generic   | Bluetooth audio                    | Generic Bluetooth route, missing name or subtype     |
| long         | Bose QuietComfort Ultra Headphones | Example of two-line name                             |
| unknown      | Output unknown                     | No trustworthy expected route                        |
| multiple     | Multiple audio outputs             | Multiple expected devices; no arbitrary first choice |
| other        | External audio                     | Known external type without special icon             |

Do not guess product subtype based solely on Bluetooth A2DP/LE type; it may represent several form
factors. If a useful name exists but subtype unknown, show name + generic audio icon + Bluetooth
glyph. Do not derive subtype from a product-name heuristic unless explicitly designed/tested later.
Connected-only information must not be displayed as an actual route. Meaningful names are nonblank,
not placeholder/model duplicates; generic fallback by type. Read-only, no scanning or pairing.
Accessibility includes full name and “Expected media output”, not actual currently playing output.

## Settings defaults (proposed)

Remember Depth true; default Depth 65; Remember bass request true but no unauthorized automatic
enable; Start on playback false and gated; Show depth in status true; notification permission OS
controlled. These are proposed defaults, not user-confirmed policy. First install off; user can
adjust settings. Fixed strength and denied notification are independent. Settings and onboarding
state images cover representative combinations, not cartesian product; compose them from axes and
use pairwise tests.
