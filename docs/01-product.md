# Product, scope and navigation

## Intent

A focused, dark-only Android bass enhancement utility. One gesture toggles the request; Depth sets
preferred strength; Signal Path shows system-reported expected media output. No ads, device
scanning, device selector, music player, equalizer bands or audio capture required for the base
experience. Broad compatibility is an aspiration, not a promise.

## Screen inventory

| Destination              | Purpose                                               | Entry / exit                                                 |
|--------------------------|-------------------------------------------------------|--------------------------------------------------------------|
| Welcome                  | Introduce sound depth                                 | First launch → compatibility                                 |
| Onboarding compatibility | Set honest expectations                               | Welcome → permissions                                        |
| Permission explanation   | Explain audio settings and notifications              | Compatibility → native prompt (if applicable) / skip → ready |
| Ready                    | Explain tap + Depth                                   | Get started → Dormant home                                   |
| Home                     | Edge-to-edge living strings, Depth, Signal Path       | App launcher / back from settings                            |
| Overflow menu            | Settings, Service status, About                       | Home top-right; dismiss outside or back                      |
| Settings                 | Remember preferences; gated automation; system access | Overflow → Home                                              |
| Notification settings    | Status visibility and content options                 | Settings; native system notification settings                |
| Quick Settings setup     | Explain OS add-tile flow                              | Settings; system add-tile UI if supported                    |
| Audio compatibility      | Session-specific capability and explanations          | Settings; service status link                                |
| Service status           | Effect result, request and recovery                   | Menu, notification, compatibility                            |
| About                    | App info, privacy, support expectations               | Settings/menu                                                |
| Native notification      | Live service result and actions                       | Android shade, Details → Service status                      |
| Native tile              | Quick toggle/request                                  | Quick Settings, long press → app as supported                |

First launch always Dormant until deliberate request. Onboarding is three steps plus a completion
page. Notification denial is not a reason to force onboarding restart or claim the effect is
blocked; respect system result. Remember request restores a preference, not an effect or
authorization to start in background. Depth lives only on Home; settings remembers it, avoiding
duplicate controls. No separate connected-device page. Existing “Compatible apps” concept becomes
Audio compatibility because static compatibility claims are unverified.

## User flow

First launch → Welcome → Compatibility → Permissions (allow/skip or OS result) → Ready → Home.
Returning launch → Home after restoring preferences and reconciling backend. Home hero →
request/revoke. Home menu → Settings / Service status / About. Settings → Notifications / Quick
Settings / Audio compatibility / Service status / About. Notification details → Service status;
disable → shared reducer. Native back follows Android navigation; no back-stack reset unless
completing onboarding.
