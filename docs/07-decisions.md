# Decisions, assumptions, unresolved issues

## Accepted from discussion

Dark-only, edge-to-edge hero, original fine string style, no home subtitle or duplicate status;
approved Depth (not Groove/Tension); Signal Path as a single read-only row, Android-reported output
not device scanning or routing; home layout is reference for the rest. Separate visual references
per meaningful state; minimal non-home screens; agent-readable docs and named assets.

## New proposed decisions requiring review

- Keep three-step onboarding plus final ready screen; add support details rather than duplicating
  home status. Settings defaults: Depth 65; remember depth/request on; automatic start off; show
  depth in notifications on. First run Dormant. Restore request preference safely, not automatic
  activation.
- Replace unverified “Compatible apps” list with session-specific compatibility information. Do not
  add a device selector. Add Multiple/External fallback to cover API outputs. Unknown route neutral.
  Generic Bluetooth icon if subtype not confirmed.
- Notification controls focus on native permission/channel and optional depth text, not custom
  persistent style or hiding required notice. Startup at boot deferred; automatic start on playback
  gated. Quick Settings uses native tile. No direct access to native notification design beyond
  supported properties.
- Onboarding/support static ribbon; settings mostly no art. About uses short static ribbon. New copy
  and exact spacing are design proposals; review them before shipping. The original screenshot is a
  style reference, not the full approved home; v2 reconstructs the latter from transcript code.

## Blockers / validation still needed

Global third-party boost is not assured (session 0 deprecated); validate effect backend, session
acquisition and legal FGS architecture. Confirm whether a compliant production implementation can
satisfy the core value proposition before committing. Need project package ID/minSdk/targetSdk/build
versions from actual repo; do not invent. Need physical device tests, accessibility contrast/large
fonts, OS-specific surfaces and release policy review. Browser preview is simulated, not Android
source, persistence, or full native behavior. Native system visuals and displayed device names are
examples. This package replaces design documents, not source code, and does not alter the user's
existing local files.
