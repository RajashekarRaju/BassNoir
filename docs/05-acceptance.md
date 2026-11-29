# Acceptance and QA

## Visual and interaction

- Compare native screenshot tests against state IDs; home anchors must preserve edge-to-edge
  one-ribbon layout, no subtitle/card/duplicate status; 42 fine strings; 15 Depth strings; 9 Signal
  Path strings. Home active/off and Bose/JBL examples differ only where relevant.
- Test widths 320/360/390/412/600dp, landscape, system insets, font scales 100/130/200%, RTL, dark
  system bar icon contrast. Scroll instead of crop. Long names wrap/truncate cleanly and
  accessibility retains full value. Check actual color contrast and 48dp targets.
- Tap full hero (not header/Depth/output). Check request, not speculative effect, semantics.
  Drag/tap Depth endpoints and midpoint, keyboard and TalkBack adjustments, RTL, fast changes and
  restore preferences; marker and native range agree. Off edits never enable effect. Fixed backend
  no fake percent. Reduced motion and background stop frames. Output row not a button.
- All screen routes, back, menu dismissal, system permission grant/deny/skip, retry and details
  actions; no unnecessary modal or false permission prompt. Onboarding complete persists; no forced
  notification grant.

## State and concurrency

| Case                          | Expected                                                                 |
|-------------------------------|--------------------------------------------------------------------------|
| First run                     | Dormant, 65 preference, route independent                                |
| Enable → success              | Starting then Awakened only after confirmed engine success               |
| Enable → no session           | Waiting, not Active                                                      |
| Enable → unsupported          | Unavailable, recovery details                                            |
| Disable before async callback | Turning off until detached and disabled; generation rejects late success |
| Native cleanup fails          | Request off; Interrupted on Home, cleanup error in Service status         |
| Lose control while on         | Interrupted or scoped Active if another session still confirmed          |
| Disconnect device             | Route updated/Unknown; no artificial effect success/failure              |
| Multiple routes               | Neutral Multiple audio outputs                                           |
| Permission denied             | Notification hidden as OS dictates; effect state unaffected              |
| Fixed-strength                | Disabled Depth adjustment for current backend; saved preference retained |
| Process death/reboot          | No stale Active; legal restart policy; reconcile                         |
| Tile & notification actions   | Same state machine; no duplicate effect handle or contradictory state    |

## Device feasibility matrix (not yet tested)

Run on representative devices at minimum supported API, 26 (channels), 31 (background starts), 33
(notification + expected routes), 34 (FGS types), 35+ (boot rules) and latest target. Physical Pixel
and at least one major OEM; wired, Bluetooth A2DP/LE, USB, speaker, multiple routes where supported.
Test local own-session fixture first, then explicitly eligible external sessions; verify control,
effect enabled, rounded strength, route changes, no audio crashes/glitches, screen-off behavior,
permission/channel restrictions, force-stop, boot, competing EQ, app update and service cleanup.
Test music/podcast/streaming apps without claiming compatibility in advance. Record API/OEM/app
version, evidence and result. Gate unsupported features before release. Audio effect verification
requires actual Android testing; the supplied previews only validate layout and simulated state
logic.
